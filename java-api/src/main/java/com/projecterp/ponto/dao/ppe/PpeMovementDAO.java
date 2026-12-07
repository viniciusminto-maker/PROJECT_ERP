package com.projecterp.ponto.dao.ppe;

import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ALMOX_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_INVENTARIO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_INVENTARIO_ITEM_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOTIVO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_ITEM_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.stringAgg;
import static org.jooq.impl.DSL.sum;

import com.projecterp.ponto.db.MasterDsl;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.ppe.InventoryHistoryDTO;
import com.projecterp.ponto.dtos.ppe.InventoryItemDTO;
import com.projecterp.ponto.dtos.ppe.MovementHistoryDTO;
import com.projecterp.ponto.dtos.ppe.PossessionDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.model.PpeRules;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * PPE movements (request, delivery, return, transfer, disposal) and their items, inventories, the employee's history and
 * possession, and the password check of the warehouse login (master users). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class PpeMovementDAO {
    private final TenantDsl tenant;
    private final MasterDsl master;

    /** a movement with the employee, company, job title, reason and warehouse names (with the binary data) */
    public record MovementRow(
            int id,
            String code,
            String type,
            String status,
            int personId,
            String name,
            Long badge,
            Integer companyId,
            String company,
            String companyDocument,
            String jobTitle,
            String warehouse,
            String warehouseName,
            String destinationWarehouse,
            String destinationName,
            Integer reasonId,
            String reason,
            String notes,
            String createdBy,
            OffsetDateTime createdAt,
            OffsetDateTime completedAt,
            String completedBy,
            BigDecimal faceSimilarity,
            Boolean faceChecked,
            String confirmation,
            String hash,
            String ip,
            String geolocation,
            String termText,
            OffsetDateTime arrivedAt,
            String receivedBy,
            OffsetDateTime cancelledAt,
            String cancelledBy,
            String cancelReason,
            String offlineId,
            OffsetDateTime sentAt,
            byte[] photo,
            byte[] itemPhoto,
            byte[] signature,
            boolean fromEmployee) {}

    /** a line of a movement with the material and the reason */
    public record ItemRow(
            int materialId,
            int quantity,
            String caNumber,
            LocalDate caValidUntil,
            BigDecimal unitPrice,
            Integer reasonId,
            LocalDate nextReplacement,
            String materialCode,
            String description,
            String materialType,
            String materialCa,
            boolean hasPhoto,
            String reason,
            Boolean returnsToStock,
            Integer replacementDays) {}

    /** a new movement */
    public record NewMovement(
            String type,
            int personId,
            String warehouse,
            String destinationWarehouse,
            Integer reasonId,
            String notes,
            String createdBy,
            String offlineId,
            OffsetDateTime createdAt,
            boolean fromEmployee) {}

    /** what the completion writes */
    public record Completion(
            String status,
            OffsetDateTime completedAt,
            String completedBy,
            byte[] photo,
            BigDecimal faceSimilarity,
            String hash,
            String ip,
            String geolocation,
            String termText,
            byte[] itemPhoto,
            boolean faceChecked,
            String confirmation,
            byte[] signature) {}

    /** an inventory with the warehouse name */
    public record InventoryRow(
            int id,
            String code,
            String warehouse,
            String warehouseName,
            String notes,
            String createdBy,
            OffsetDateTime createdAt,
            String hash) {}

    /** a counted line of an inventory */
    public record InventoryLine(
            int materialId, String materialCode, String description, String caNumber, int system, int counted) {}

    /** id and code of an inventory already received */
    public record InventoryRef(int id, String code) {}

    /* ======================================================================= helpers shared with the queries */

    /** "2x LUVA, 1x BOTA" of a movement */
    static Field<String> itemsText(Field<Integer> movementId) {
        var i = EPI_MOV_ITEM_API.as("ti");
        var m = EPI_MATERIAL_API.as("tm");
        return field(select(stringAgg(
                                i.QUANTIDADE
                                        .cast(SQLDataType.VARCHAR)
                                        .concat(inline("x "))
                                        .concat(m.DESCRICAO),
                                ", ")
                        .orderBy(m.DESCRICAO))
                .from(i)
                .join(m)
                .on(m.ID.eq(i.MATERIAL_ID))
                .where(i.MOV_ID.eq(movementId)));
    }

    /**
     * completed movements that change what an employee holds: deliveries (+), returns (-) and disposals of an item
     * that was with the employee (-, do_colaborador); a disposal from the warehouse stock does not count
     */
    static Condition holding(com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovApi v) {
        return v.STATUS
                .eq(PpeMovementStatus.COMPLETED.dbValue())
                .and(v.TIPO.in(PpeMovementType.DELIVERY.dbValue(), PpeMovementType.RETURN.dbValue())
                        .or(v.TIPO.eq(PpeMovementType.DISPOSAL.dbValue()).and(v.DO_COLABORADOR.isTrue())));
    }

    /** last completion time of the deliveries */
    static Field<OffsetDateTime> lastDelivery(com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovApi v) {
        return max(v.CONCLUIDO_EM).filterWhere(v.TIPO.eq(PpeMovementType.DELIVERY.dbValue()));
    }

    /** the next replacement written in the LAST delivery */
    static Field<LocalDate> nextReplacement(
            com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovApi v,
            com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovItemApi i) {
        return DSL.arrayGet(
                DSL.arrayAgg(i.PROXIMA_TROCA)
                        .orderBy(v.CONCLUIDO_EM.desc())
                        .filterWhere(v.TIPO.eq(PpeMovementType.DELIVERY.dbValue())),
                1);
    }

    static Field<BigDecimal> balance(
            com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovApi v,
            com.projecterp.ponto.jooq.entities.tenant.tables.EpiMovItemApi i) {
        return sum(PpeDAO.signedQuantity(v.TIPO, i.QUANTIDADE));
    }

    static String iso(LocalDate d) {
        return d == null ? null : d.toString();
    }

    /* ======================================================================= movements */

    public Integer movementByOfflineId(String offlineId) {
        var v = EPI_MOV_API;
        return tenant.dsl()
                .select(v.ID)
                .from(v)
                .where(v.OFFLINE_ID.eq(offlineId))
                .fetchOne(v.ID);
    }

    public int insertMovement(NewMovement n) {
        var v = EPI_MOV_API;
        return tenant.dsl()
                .insertInto(v)
                .set(v.TIPO, n.type())
                .set(v.PESSOA, n.personId())
                .set(v.ALMOX, n.warehouse())
                .set(v.ALMOX_DESTINO, n.destinationWarehouse())
                .set(v.MOTIVO_ID, n.reasonId())
                .set(v.OBS, n.notes())
                .set(v.CRIADO_POR, n.createdBy())
                .set(v.OFFLINE_ID, n.offlineId())
                .set(v.DO_COLABORADOR, n.fromEmployee())
                .set(v.CRIADO_EM, n.createdAt() == null ? currentOffsetDateTime() : DSL.val(n.createdAt()))
                .returningResult(v.ID)
                .fetchOne(v.ID);
    }

    public void setCode(int id, String code) {
        var v = EPI_MOV_API;
        tenant.dsl().update(v).set(v.CODIGO, code).where(v.ID.eq(id)).execute();
    }

    public void insertItem(int movementId, int materialId, int quantity, BigDecimal unitPrice, Integer reasonId) {
        var i = EPI_MOV_ITEM_API;
        tenant.dsl()
                .insertInto(i)
                .set(i.MOV_ID, movementId)
                .set(i.MATERIAL_ID, materialId)
                .set(i.QUANTIDADE, quantity)
                .set(i.VALOR_UNIT, unitPrice)
                .set(i.MOTIVO_ID, reasonId)
                .execute();
    }

    public MovementRow movement(int id) {
        var v = EPI_MOV_API.as("v");
        var p = HS_TB_01170.as("p");
        var e = HS_TB_01050.as("e");
        var c = HS_TB_01160.as("c");
        var mo = EPI_MOTIVO_API.as("mo");
        var ao = EPI_ALMOX_API.as("ao");
        var ad = EPI_ALMOX_API.as("ad");
        return tenant.dsl()
                .select(
                        v.ID,
                        v.CODIGO,
                        v.TIPO,
                        v.STATUS,
                        v.PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        e.DS_RZ_TB_01050,
                        coalesce(nullif(e.DS_CNPJ_TB_01050, inline("")), e.DS_CPF_TB_01050)
                                .as("company_document"),
                        c.DS_DESC_01160,
                        v.ALMOX,
                        ao.DESCRICAO.as("warehouse_name"),
                        v.ALMOX_DESTINO,
                        ad.DESCRICAO.as("destination_name"),
                        v.MOTIVO_ID,
                        mo.DESCRICAO.as("reason"),
                        v.OBS,
                        v.CRIADO_POR,
                        v.CRIADO_EM,
                        v.CONCLUIDO_EM,
                        v.CONCLUIDO_POR,
                        v.SIMILARIDADE,
                        v.ROSTO_CONFERIDO,
                        v.CONFIRMACAO,
                        v.HASH,
                        v.IP,
                        v.GEO,
                        v.TEXTO_TERMO,
                        v.CHEGADA_EM,
                        v.CHEGADA_POR,
                        v.CANCELADO_EM,
                        v.CANCELADO_POR,
                        v.MOTIVO_CANCEL,
                        v.OFFLINE_ID,
                        v.ENVIADO_EM,
                        v.FOTO,
                        v.FOTO_ITEM,
                        v.ASSINATURA,
                        v.DO_COLABORADOR)
                .from(v)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(v.PESSOA))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .leftJoin(mo)
                .on(mo.ID.eq(v.MOTIVO_ID))
                .leftJoin(ao)
                .on(ao.CODIGO.eq(v.ALMOX))
                .leftJoin(ad)
                .on(ad.CODIGO.eq(v.ALMOX_DESTINO))
                .where(v.ID.eq(id))
                .fetchOne(r -> new MovementRow(
                        r.get(v.ID),
                        r.get(v.CODIGO),
                        r.get(v.TIPO),
                        r.get(v.STATUS),
                        r.get(v.PESSOA),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(p.FK_EMPR_HS_TB_01170),
                        r.get(e.DS_RZ_TB_01050),
                        r.get("company_document", String.class),
                        r.get(c.DS_DESC_01160),
                        r.get(v.ALMOX),
                        r.get("warehouse_name", String.class),
                        r.get(v.ALMOX_DESTINO),
                        r.get("destination_name", String.class),
                        r.get(v.MOTIVO_ID),
                        r.get("reason", String.class),
                        r.get(v.OBS),
                        r.get(v.CRIADO_POR),
                        r.get(v.CRIADO_EM),
                        r.get(v.CONCLUIDO_EM),
                        r.get(v.CONCLUIDO_POR),
                        r.get(v.SIMILARIDADE),
                        r.get(v.ROSTO_CONFERIDO),
                        r.get(v.CONFIRMACAO),
                        r.get(v.HASH),
                        r.get(v.IP),
                        r.get(v.GEO),
                        r.get(v.TEXTO_TERMO),
                        r.get(v.CHEGADA_EM),
                        r.get(v.CHEGADA_POR),
                        r.get(v.CANCELADO_EM),
                        r.get(v.CANCELADO_POR),
                        r.get(v.MOTIVO_CANCEL),
                        r.get(v.OFFLINE_ID),
                        r.get(v.ENVIADO_EM),
                        r.get(v.FOTO),
                        r.get(v.FOTO_ITEM),
                        r.get(v.ASSINATURA),
                        Boolean.TRUE.equals(r.get(v.DO_COLABORADOR))));
    }

    public List<ItemRow> movementItems(int movementId) {
        var i = EPI_MOV_ITEM_API.as("i");
        var m = EPI_MATERIAL_API.as("m");
        var mo = EPI_MOTIVO_API.as("mo");
        return tenant.dsl()
                .select(
                        i.MATERIAL_ID,
                        i.QUANTIDADE,
                        i.CA,
                        i.CA_VALIDADE,
                        i.VALOR_UNIT,
                        i.MOTIVO_ID,
                        i.PROXIMA_TROCA,
                        m.CODIGO,
                        m.DESCRICAO,
                        m.TIPO,
                        m.CA.as("material_ca"),
                        field(m.FOTO.isNotNull()).as("has_photo"),
                        mo.DESCRICAO.as("reason"),
                        mo.VOLTA_ESTOQUE,
                        m.TROCA_DIAS)
                .from(i)
                .join(m)
                .on(m.ID.eq(i.MATERIAL_ID))
                .leftJoin(mo)
                .on(mo.ID.eq(i.MOTIVO_ID))
                .where(i.MOV_ID.eq(movementId))
                .orderBy(m.DESCRICAO)
                .fetch(r -> new ItemRow(
                        r.get(i.MATERIAL_ID),
                        r.get(i.QUANTIDADE),
                        r.get(i.CA),
                        r.get(i.CA_VALIDADE),
                        r.get(i.VALOR_UNIT),
                        r.get(i.MOTIVO_ID),
                        r.get(i.PROXIMA_TROCA),
                        r.get(m.CODIGO),
                        r.get(m.DESCRICAO),
                        r.get(m.TIPO),
                        r.get("material_ca", String.class),
                        Boolean.TRUE.equals(r.get("has_photo", Boolean.class)),
                        r.get("reason", String.class),
                        r.get(mo.VOLTA_ESTOQUE),
                        r.get(m.TROCA_DIAS)));
    }

    public void confirmArrival(int id, String user) {
        var v = EPI_MOV_API;
        tenant.dsl()
                .update(v)
                .set(v.STATUS, PpeMovementStatus.COMPLETED.dbValue())
                .set(v.CHEGADA_EM, currentOffsetDateTime())
                .set(v.CHEGADA_POR, user)
                .where(v.ID.eq(id))
                .execute();
    }

    public void setWarehouse(int id, String warehouse) {
        var v = EPI_MOV_API;
        tenant.dsl().update(v).set(v.ALMOX, warehouse).where(v.ID.eq(id)).execute();
    }

    /** the database clock (the time written in movements and inventories) */
    public OffsetDateTime now() {
        return tenant.dsl().select(currentOffsetDateTime()).fetchOne(0, OffsetDateTime.class);
    }

    /** a movement done offline: when it reached the server and the device id (kept if it had one) */
    public void markOffline(int id, String offlineId) {
        var v = EPI_MOV_API;
        tenant.dsl()
                .update(v)
                .set(v.ENVIADO_EM, currentOffsetDateTime())
                .set(v.OFFLINE_ID, coalesce(v.OFFLINE_ID, DSL.val(offlineId, v.OFFLINE_ID)))
                .where(v.ID.eq(id))
                .execute();
    }

    public void updateItemCa(
            int movementId, int materialId, String caNumber, LocalDate caValidUntil, LocalDate nextReplacement) {
        var i = EPI_MOV_ITEM_API;
        tenant.dsl()
                .update(i)
                .set(i.CA, caNumber)
                .set(i.CA_VALIDADE, caValidUntil)
                .set(i.PROXIMA_TROCA, nextReplacement)
                .where(i.MOV_ID.eq(movementId))
                .and(i.MATERIAL_ID.eq(materialId))
                .execute();
    }

    public void complete(int id, Completion c) {
        var v = EPI_MOV_API;
        tenant.dsl()
                .update(v)
                .set(v.STATUS, c.status())
                .set(v.CONCLUIDO_EM, c.completedAt())
                .set(v.CONCLUIDO_POR, c.completedBy())
                .set(v.FOTO, c.photo())
                .set(v.SIMILARIDADE, c.faceSimilarity())
                .set(v.HASH, c.hash())
                .set(v.IP, c.ip())
                .set(v.GEO, c.geolocation())
                .set(v.TEXTO_TERMO, c.termText())
                .set(v.FOTO_ITEM, c.itemPhoto())
                .set(v.ROSTO_CONFERIDO, c.faceChecked())
                .set(v.CONFIRMACAO, c.confirmation())
                .set(v.ASSINATURA, c.signature())
                .where(v.ID.eq(id))
                .execute();
    }

    /** false when the movement is not pending */
    public boolean cancel(int id, String user, String reason) {
        var v = EPI_MOV_API;
        return tenant.dsl()
                        .update(v)
                        .set(v.STATUS, PpeMovementStatus.CANCELLED.dbValue())
                        .set(v.CANCELADO_EM, currentOffsetDateTime())
                        .set(v.CANCELADO_POR, user)
                        .set(v.MOTIVO_CANCEL, reason)
                        .where(v.ID.eq(id))
                        .and(v.STATUS.eq(PpeMovementStatus.PENDING.dbValue()))
                        .execute()
                > 0;
    }

    /**
     * movements of an employee: the history (all, newest first, 40) or the app requests (without the cancelled ones, by
     * completion or creation, 30)
     */
    public List<MovementHistoryDTO> history(int personId, boolean appRequests) {
        var v = EPI_MOV_API.as("v");
        return tenant.dsl()
                .select(
                        v.ID,
                        v.CODIGO,
                        v.TIPO,
                        v.STATUS,
                        v.CRIADO_EM,
                        v.CONCLUIDO_EM,
                        appRequests ? DSL.inline(null, v.SIMILARIDADE) : v.SIMILARIDADE,
                        itemsText(v.ID))
                .from(v)
                .where(v.PESSOA.eq(personId))
                .and(appRequests ? v.STATUS.ne(PpeMovementStatus.CANCELLED.dbValue()) : DSL.noCondition())
                .orderBy(appRequests ? coalesce(v.CONCLUIDO_EM, v.CRIADO_EM).desc() : v.CRIADO_EM.desc())
                .limit(appRequests ? PpeRules.APP_REQUESTS_LIMIT : PpeRules.HISTORY_LIMIT)
                .fetch(r -> new MovementHistoryDTO(
                        r.value1(),
                        r.value2(),
                        PpeMovementType.nameOf(r.value3()),
                        PpeMovementStatus.nameOf(r.value4()),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    /** pending deliveries (requests) of an employee */
    public int pendingRequests(int personId) {
        var v = EPI_MOV_API;
        return tenant.dsl()
                .fetchCount(
                        v,
                        v.PESSOA
                                .eq(personId)
                                .and(v.TIPO.eq(PpeMovementType.DELIVERY.dbValue()))
                                .and(v.STATUS.eq(PpeMovementStatus.PENDING.dbValue())));
    }

    /** what the employee holds (only materials with a balance above zero) */
    public List<PossessionDTO> possession(int personId) {
        var i = EPI_MOV_ITEM_API.as("i");
        var v = EPI_MOV_API.as("v");
        var m = EPI_MATERIAL_API.as("m");
        Field<Boolean> hasPhoto = field(m.FOTO.isNotNull());
        Field<BigDecimal> balance = balance(v, i);
        return tenant.dsl()
                .select(
                        i.MATERIAL_ID,
                        m.DESCRICAO,
                        m.CA,
                        m.TIPO,
                        hasPhoto,
                        balance,
                        lastDelivery(v),
                        nextReplacement(v, i))
                .from(i)
                .join(v)
                .on(v.ID.eq(i.MOV_ID))
                .join(m)
                .on(m.ID.eq(i.MATERIAL_ID))
                .where(holding(v))
                .and(v.PESSOA.eq(personId))
                .groupBy(i.MATERIAL_ID, m.DESCRICAO, m.CA, m.TIPO, hasPhoto)
                .having(balance.gt(BigDecimal.ZERO))
                .fetch(r -> new PossessionDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        PpeMaterialType.fromStored(r.value4()),
                        Boolean.TRUE.equals(r.value5()),
                        PpeDAO.intOf(r.value6()),
                        r.value7(),
                        iso(r.value8())));
    }

    /* ======================================================================= warehouse password (master) */

    /** the password hashes of the active panel users with this login */
    public List<String> passwordHashes(String login) {
        var u = USUARIOS_API;
        return master.dsl()
                .select(u.DS_SENHA)
                .from(u)
                .where(u.DS_LOGIN.eq(login))
                .and(u.CK_ATIVO.isTrue())
                .fetch(u.DS_SENHA);
    }

    /* ======================================================================= inventory */

    public InventoryRef inventoryByOfflineId(String offlineId) {
        var n = EPI_INVENTARIO_API;
        return tenant.dsl()
                .select(n.ID, n.CODIGO)
                .from(n)
                .where(n.OFFLINE_ID.eq(offlineId))
                .fetchOne(r -> new InventoryRef(r.value1(), r.value2()));
    }

    public int insertInventory(String warehouse, String notes, String user, String offlineId) {
        var n = EPI_INVENTARIO_API;
        return tenant.dsl()
                .insertInto(n)
                .set(n.ALMOX, warehouse)
                .set(n.OBS, notes)
                .set(n.CRIADO_POR, user)
                .set(n.OFFLINE_ID, offlineId)
                .returningResult(n.ID)
                .fetchOne(n.ID);
    }

    public void insertInventoryItem(int inventoryId, int materialId, int system, int counted) {
        var t = EPI_INVENTARIO_ITEM_API;
        tenant.dsl()
                .insertInto(t)
                .set(t.INV_ID, inventoryId)
                .set(t.MATERIAL_ID, materialId)
                .set(t.SISTEMA, system)
                .set(t.CONTADO, counted)
                .execute();
    }

    public void finishInventory(int id, String code, OffsetDateTime createdAt, String hash) {
        var n = EPI_INVENTARIO_API;
        tenant.dsl()
                .update(n)
                .set(n.CODIGO, code)
                .set(n.CRIADO_EM, createdAt)
                .set(n.HASH, hash)
                .where(n.ID.eq(id))
                .execute();
    }

    public InventoryRow inventory(int id) {
        var n = EPI_INVENTARIO_API.as("n");
        var a = EPI_ALMOX_API.as("a");
        return tenant.dsl()
                .select(n.ID, n.CODIGO, n.ALMOX, a.DESCRICAO, n.OBS, n.CRIADO_POR, n.CRIADO_EM, n.HASH)
                .from(n)
                .leftJoin(a)
                .on(a.CODIGO.eq(n.ALMOX))
                .where(n.ID.eq(id))
                .fetchOne(r -> new InventoryRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    public List<InventoryLine> inventoryLines(int inventoryId) {
        var t = EPI_INVENTARIO_ITEM_API.as("t");
        var m = EPI_MATERIAL_API.as("m");
        return tenant.dsl()
                .select(t.MATERIAL_ID, m.CODIGO, m.DESCRICAO, m.CA, t.SISTEMA, t.CONTADO)
                .from(t)
                .join(m)
                .on(m.ID.eq(t.MATERIAL_ID))
                .where(t.INV_ID.eq(inventoryId))
                .orderBy(m.DESCRICAO)
                .fetch(r -> new InventoryLine(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    /** the active materials that control stock and their quantity in the warehouse */
    public List<InventoryItemDTO> inventoryItems(String warehouse) {
        var m = EPI_MATERIAL_API.as("m");
        var e = com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ESTOQUE_API.as("e");
        return tenant.dsl()
                .select(
                        m.ID,
                        m.CODIGO,
                        m.DESCRICAO,
                        m.CA,
                        m.TIPO,
                        field(m.FOTO.isNotNull()),
                        coalesce(e.QUANTIDADE, inline(0)))
                .from(m)
                .leftJoin(e)
                .on(e.MATERIAL_ID.eq(m.ID).and(e.ALMOX.eq(warehouse)))
                .where(m.ATIVO.isTrue())
                .and(m.CONTROLA_ESTOQUE.isTrue())
                .orderBy(m.DESCRICAO)
                .fetch(r -> new InventoryItemDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        PpeMaterialType.fromStored(r.value5()),
                        Boolean.TRUE.equals(r.value6()),
                        r.value7()));
    }

    /** the last 30 inventories of the warehouse */
    public List<InventoryHistoryDTO> inventoryHistory(String warehouse) {
        var n = EPI_INVENTARIO_API.as("n");
        var t = EPI_INVENTARIO_ITEM_API.as("t");
        return tenant.dsl()
                .select(
                        n.ID,
                        n.CODIGO,
                        n.CRIADO_EM,
                        n.CRIADO_POR,
                        n.OBS,
                        count(t.MATERIAL_ID),
                        count(t.MATERIAL_ID).filterWhere(t.CONTADO.ne(t.SISTEMA)),
                        coalesce(sum(t.CONTADO.minus(t.SISTEMA)), inline(BigDecimal.ZERO)))
                .from(n)
                .leftJoin(t)
                .on(t.INV_ID.eq(n.ID))
                .where(n.ALMOX.eq(warehouse))
                .groupBy(n.ID, n.CODIGO, n.CRIADO_EM, n.CRIADO_POR, n.OBS)
                .orderBy(n.CRIADO_EM.desc())
                .limit(PpeRules.INVENTORY_HISTORY_LIMIT)
                .fetch(r -> new InventoryHistoryDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        PpeDAO.intOf(r.value8())));
    }
}

package com.projecterp.ponto.dao.ppe;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ESTOQUE_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_ITEM_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_CARGO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_TRANSACAO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.stringAgg;
import static org.jooq.impl.DSL.sum;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.ppe.MovementSummaryDTO;
import com.projecterp.ponto.dtos.ppe.OfflinePendingDTO;
import com.projecterp.ponto.dtos.ppe.OfflinePersonDTO;
import com.projecterp.ponto.dtos.ppe.OfflinePossessionDTO;
import com.projecterp.ponto.dtos.ppe.OfflineProfileDTO;
import com.projecterp.ponto.dtos.ppe.OfflineStockDTO;
import com.projecterp.ponto.dtos.ppe.PanelPossessionDTO;
import com.projecterp.ponto.dtos.ppe.StockItemDTO;
import com.projecterp.ponto.dtos.ppe.StockTransactionDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.enums.PpeStockTransactionType;
import com.projecterp.ponto.model.PpeRules;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * The PPE reads behind the stock screen, the movements list, the panel, the reports and the offline package of the app.
 * jOOQ only; the company scope of the caller always through PersonConditions.companyScope.
 */
@Repository
@RequiredArgsConstructor
public class PpeQueryDAO {
    private final TenantDsl tenant;

    /** the filters of the movements list (null = no filter); from/until compare the completion (or creation) time */
    public record MovementFilter(
            String status,
            String type,
            OffsetDateTime from,
            OffsetDateTime until,
            String q,
            List<Integer> companyIds) {}

    /** count of movements by type and status */
    public record StatusCount(String type, String status, int count) {}

    /** an item quantity delivered or returned at a time (monthly chart) */
    public record MonthlyRow(OffsetDateTime completedAt, String type, int quantity) {}

    /* ======================================================================= stock */

    /** stock of the active materials that control stock (warehouse null = all warehouses) */
    public List<StockItemDTO> stock(String warehouse) {
        var m = EPI_MATERIAL_API.as("m");
        var e = EPI_ESTOQUE_API.as("e");
        Field<Boolean> hasPhoto = field(m.FOTO.isNotNull());
        Field<BigDecimal> quantity = coalesce(
                sum(e.QUANTIDADE).filterWhere(warehouse == null ? DSL.trueCondition() : e.ALMOX.eq(warehouse)),
                inline(BigDecimal.ZERO));
        Field<String> byWarehouse = stringAgg(
                        e.ALMOX.concat(inline(": ")).concat(e.QUANTIDADE.cast(SQLDataType.VARCHAR)), " · ")
                .orderBy(e.ALMOX)
                .filterWhere(e.QUANTIDADE.ne(0));
        return tenant.dsl()
                .select(m.ID, m.CODIGO, m.DESCRICAO, m.CA, m.ESTOQUE_MINIMO, m.TIPO, hasPhoto, quantity, byWarehouse)
                .from(m)
                .leftJoin(e)
                .on(e.MATERIAL_ID.eq(m.ID))
                .where(m.ATIVO.isTrue())
                .and(m.CONTROLA_ESTOQUE.isTrue())
                .groupBy(m.ID, m.CODIGO, m.DESCRICAO, m.CA, m.ESTOQUE_MINIMO, m.TIPO, hasPhoto)
                .orderBy(m.DESCRICAO)
                .fetch(r -> new StockItemDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        PpeMaterialType.fromStored(r.value6()),
                        Boolean.TRUE.equals(r.value7()),
                        PpeDAO.intOf(r.value8()),
                        r.value9()));
    }

    /** the last 60 transactions (of the warehouse, as origin or destination) */
    public List<StockTransactionDTO> stockTransactions(String warehouse) {
        var t = EPI_TRANSACAO_API.as("t");
        var m = EPI_MATERIAL_API.as("m");
        return tenant.dsl()
                .select(t.DATA, t.TIPO, t.QUANTIDADE, t.ALMOX, t.ALMOX_DESTINO, t.USUARIO, t.OBS, t.MOV_ID, m.DESCRICAO)
                .from(t)
                .join(m)
                .on(m.ID.eq(t.MATERIAL_ID))
                .where(
                        warehouse == null
                                ? DSL.noCondition()
                                : t.ALMOX.eq(warehouse).or(t.ALMOX_DESTINO.eq(warehouse)))
                .orderBy(t.DATA.desc())
                .limit(PpeRules.TRANSACTIONS_LIMIT)
                .fetch(r -> new StockTransactionDTO(
                        r.value1(),
                        PpeStockTransactionType.nameOf(r.value2()),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9()));
    }

    /* ======================================================================= movements */

    public List<MovementSummaryDTO> movements(MovementFilter f) {
        var v = EPI_MOV_API.as("v");
        var p = HS_TB_01170.as("p");
        var i = EPI_MOV_ITEM_API.as("qi");
        Field<Integer> quantity = field(
                select(coalesce(sum(i.QUANTIDADE), inline(BigDecimal.ZERO)).cast(SQLDataType.INTEGER))
                        .from(i)
                        .where(i.MOV_ID.eq(v.ID)));
        Field<OffsetDateTime> when = coalesce(v.CONCLUIDO_EM, v.CRIADO_EM);
        Condition search = f.q().isEmpty()
                ? DSL.noCondition()
                : PpeDAO.nameOrBadge(p, f.q())
                        .or(v.CODIGO.collate(DSL.collation(DSL.name("C"))).likeIgnoreCase(f.q()));
        return tenant.dsl()
                .select(
                        v.ID,
                        v.CODIGO,
                        v.TIPO,
                        v.STATUS,
                        v.PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        v.ALMOX,
                        v.ALMOX_DESTINO,
                        v.CRIADO_EM,
                        v.CRIADO_POR,
                        v.CONCLUIDO_EM,
                        v.CONCLUIDO_POR,
                        v.SIMILARIDADE,
                        v.ROSTO_CONFERIDO,
                        PpeMovementDAO.itemsText(v.ID),
                        quantity)
                .from(v)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(v.PESSOA))
                .where(f.status() == null ? DSL.noCondition() : v.STATUS.eq(f.status()))
                .and(f.type() == null ? DSL.noCondition() : v.TIPO.eq(f.type()))
                .and(PersonConditions.companyScope(p, f.companyIds()))
                .and(f.from() == null ? DSL.noCondition() : when.ge(f.from()))
                .and(f.until() == null ? DSL.noCondition() : when.lt(f.until()))
                .and(search)
                .orderBy(v.CRIADO_EM.desc())
                .limit(PpeRules.MOVEMENTS_LIMIT)
                .fetch(r -> new MovementSummaryDTO(
                        r.get(v.ID),
                        r.get(v.CODIGO),
                        PpeMovementType.nameOf(r.get(v.TIPO)),
                        PpeMovementStatus.nameOf(r.get(v.STATUS)),
                        r.get(v.PESSOA),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(v.ALMOX),
                        r.get(v.ALMOX_DESTINO),
                        r.get(v.CRIADO_EM),
                        r.get(v.CRIADO_POR),
                        r.get(v.CONCLUIDO_EM),
                        r.get(v.CONCLUIDO_POR),
                        r.get(v.SIMILARIDADE),
                        r.get(v.ROSTO_CONFERIDO),
                        r.value16(),
                        r.value17() == null ? 0 : r.value17()));
    }

    /* ======================================================================= panel */

    /** who holds what (balance above zero) in the caller's companies, by name and item */
    public List<PanelPossessionDTO> panelPossession(List<Integer> companyIds) {
        var i = EPI_MOV_ITEM_API.as("i");
        var v = EPI_MOV_API.as("v");
        var m = EPI_MATERIAL_API.as("m");
        var p = HS_TB_01170.as("p");
        var c = HS_TB_01160.as("c");
        Field<BigDecimal> balance = PpeMovementDAO.balance(v, i);
        return tenant.dsl()
                .select(
                        v.PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        c.DS_DESC_01160,
                        i.MATERIAL_ID,
                        m.DESCRICAO,
                        m.CA,
                        balance,
                        PpeMovementDAO.lastDelivery(v),
                        PpeMovementDAO.nextReplacement(v, i))
                .from(i)
                .join(v)
                .on(v.ID.eq(i.MOV_ID))
                .join(m)
                .on(m.ID.eq(i.MATERIAL_ID))
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(v.PESSOA))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PpeMovementDAO.holding(v))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(
                        v.PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        c.DS_DESC_01160,
                        i.MATERIAL_ID,
                        m.DESCRICAO,
                        m.CA)
                .having(balance.gt(BigDecimal.ZERO))
                .orderBy(p.DS_NOME_HS_TB_01170, m.DESCRICAO)
                .fetch(r -> new PanelPossessionDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        PpeDAO.intOf(r.value8()),
                        r.value9(),
                        PpeMovementDAO.iso(r.value10())));
    }

    /** pending and in transit movements by type and status (whole tenant, as the legacy panel) */
    public List<StatusCount> openCounts() {
        var v = EPI_MOV_API;
        return tenant.dsl()
                .select(v.TIPO, v.STATUS, count())
                .from(v)
                .where(v.STATUS.in(PpeMovementStatus.PENDING.dbValue(), PpeMovementStatus.IN_TRANSIT.dbValue()))
                .groupBy(v.TIPO, v.STATUS)
                .fetch(r -> new StatusCount(r.value1(), r.value2(), r.value3()));
    }

    /** item quantities of the deliveries and returns completed since the given time */
    public List<MonthlyRow> deliveriesAndReturnsSince(OffsetDateTime since) {
        var v = EPI_MOV_API.as("v");
        var i = EPI_MOV_ITEM_API.as("i");
        return tenant.dsl()
                .select(v.CONCLUIDO_EM, v.TIPO, i.QUANTIDADE)
                .from(v)
                .join(i)
                .on(i.MOV_ID.eq(v.ID))
                .where(v.CONCLUIDO_EM.ge(since))
                .and(v.TIPO.in(PpeMovementType.DELIVERY.dbValue(), PpeMovementType.RETURN.dbValue()))
                .fetch(r -> new MonthlyRow(r.value1(), r.value2(), r.value3()));
    }

    /* ======================================================================= offline package */

    public List<OfflinePersonDTO> people(List<Integer> companyIds) {
        var p = HS_TB_01170.as("p");
        var c = HS_TB_01160.as("c");
        var f = FACES.as("hf");
        Field<Boolean> hasFace = field(exists(selectOne()
                .from(f)
                .where(f.FK_ID_HS_TB_01170.eq(p.PK_ID_HS_TB_01170.cast(SQLDataType.VARCHAR)))
                .and(f.FACE_DESCRIPTOR.isNotNull())));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        c.DS_DESC_01160,
                        p.FK_CARG_HS_TB_01170,
                        hasFace)
                .from(p)
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new OfflinePersonDTO(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), Boolean.TRUE.equals(r.value6())));
    }

    /** the materials each job title asks for (active profiles and materials) */
    public List<OfflineProfileDTO> profiles() {
        var pc = EPI_PERFIL_CARGO_API.as("pc");
        var pf = EPI_PERFIL_API.as("pf");
        var pm = EPI_PERFIL_MATERIAL_API.as("pm");
        var m = EPI_MATERIAL_API.as("m");
        return tenant.dsl()
                .select(pc.CARGO_ID, pm.MATERIAL_ID, max(pm.QUANTIDADE), min(coalesce(pm.TROCA_DIAS, m.TROCA_DIAS)))
                .from(pc)
                .join(pf)
                .on(pf.ID.eq(pc.PERFIL_ID).and(pf.ATIVO.isTrue()))
                .join(pm)
                .on(pm.PERFIL_ID.eq(pf.ID))
                .join(m)
                .on(m.ID.eq(pm.MATERIAL_ID).and(m.ATIVO.isTrue()))
                .groupBy(pc.CARGO_ID, pm.MATERIAL_ID)
                .fetch(r -> new OfflineProfileDTO(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** what each employee of the caller's companies holds */
    public List<OfflinePossessionDTO> possession(List<Integer> companyIds) {
        var i = EPI_MOV_ITEM_API.as("i");
        var v = EPI_MOV_API.as("v");
        var p = HS_TB_01170.as("pe");
        Field<BigDecimal> balance = PpeMovementDAO.balance(v, i);
        return tenant.dsl()
                .select(
                        v.PESSOA,
                        i.MATERIAL_ID,
                        balance,
                        PpeMovementDAO.lastDelivery(v),
                        PpeMovementDAO.nextReplacement(v, i))
                .from(i)
                .join(v)
                .on(v.ID.eq(i.MOV_ID))
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(v.PESSOA))
                .where(PpeMovementDAO.holding(v))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(v.PESSOA, i.MATERIAL_ID)
                .having(balance.gt(BigDecimal.ZERO))
                .fetch(r -> new OfflinePossessionDTO(
                        r.value1(), r.value2(), PpeDAO.intOf(r.value3()), r.value4(), PpeMovementDAO.iso(r.value5())));
    }

    /** pending deliveries (requests) of the caller's companies, oldest first */
    public List<OfflinePendingDTO> pendingDeliveries(List<Integer> companyIds) {
        var v = EPI_MOV_API.as("v");
        var p = HS_TB_01170.as("p");
        return tenant.dsl()
                .select(
                        v.ID,
                        v.CODIGO,
                        v.PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        v.CRIADO_EM,
                        v.CRIADO_POR,
                        v.ALMOX,
                        PpeMovementDAO.itemsText(v.ID))
                .from(v)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(v.PESSOA))
                .where(v.TIPO.eq(PpeMovementType.DELIVERY.dbValue()))
                .and(v.STATUS.eq(PpeMovementStatus.PENDING.dbValue()))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(v.CRIADO_EM)
                .fetch(r -> new OfflinePendingDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    public List<OfflineStockDTO> stockRows() {
        var e = EPI_ESTOQUE_API;
        return tenant.dsl()
                .select(e.ALMOX, e.MATERIAL_ID, e.QUANTIDADE)
                .from(e)
                .fetch(r -> new OfflineStockDTO(r.value1(), r.value2(), r.value3()));
    }
}

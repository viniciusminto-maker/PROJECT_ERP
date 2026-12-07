package com.projecterp.ponto.dao.ppe;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ALMOX_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ESTOQUE_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_GESTOR_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOTIVO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_ITEM_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PARAM_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_CARGO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_PERFIL_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_TRANSACAO_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.defaultValue;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.stringAgg;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.ppe.EmployeeSummaryDTO;
import com.projecterp.ponto.dtos.ppe.JobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ManagerDTO;
import com.projecterp.ponto.dtos.ppe.MaterialStockDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.ProfileItemDTO;
import com.projecterp.ponto.dtos.ppe.ProfileJobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialDTO;
import com.projecterp.ponto.dtos.ppe.ReasonDTO;
import com.projecterp.ponto.dtos.ppe.WarehouseDTO;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.jooq.entities.tenant.tables.EpiMaterialApi;
import com.projecterp.ponto.model.PpeRules;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Materials and PPE registrations of the session's tenant (epi_*_api tables, created by db/base/V5): materials, profiles,
 * warehouses, reasons, settings, stock, managers, employees and the face data used by the term. jOOQ only (TenantDsl);
 * the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class PpeDAO {
    private final TenantDsl tenant;

    /** a material with its total stock and how much is with the employees */
    public record MaterialRow(
            int id,
            String code,
            String description,
            String type,
            String caNumber,
            LocalDate caValidUntil,
            String caStatus,
            String caManufacturer,
            String caEquipment,
            Integer replacementDays,
            BigDecimal unitPrice,
            int minimumStock,
            Integer maxRequest,
            boolean controlsStock,
            boolean active,
            boolean hasPhoto,
            String photoSource,
            int stock,
            int inCirculation) {}

    /** the columns a material save writes */
    public record MaterialValues(
            String code,
            String description,
            String type,
            String caNumber,
            LocalDate caValidUntil,
            String caStatus,
            String caManufacturer,
            String caEquipment,
            String caDescription,
            OffsetDateTime caCheckedAt,
            Integer replacementDays,
            BigDecimal unitPrice,
            int minimumStock,
            Integer maxRequest,
            boolean controlsStock,
            boolean active) {}

    /** a photo and its content type */
    public record Photo(byte[] bytes, String contentType) {}

    /** description and stock control of a material (stock moves) */
    public record StockControl(String description, boolean controlsStock) {}

    /** a person with company and job title (the active flag is only "not deleted") */
    public record PersonRow(
            int personId,
            String name,
            Long badge,
            String jobTitle,
            Integer jobTitleId,
            String company,
            Integer companyId) {}

    /* ======================================================================= materials */

    private static final EpiMaterialApi M = EPI_MATERIAL_API.as("m");

    private static List<SelectField<?>> materialFields() {
        var e = EPI_ESTOQUE_API.as("se");
        var i = EPI_MOV_ITEM_API.as("ci");
        var v = EPI_MOV_API.as("cv");
        Field<BigDecimal> stock =
                select(sum(e.QUANTIDADE)).from(e).where(e.MATERIAL_ID.eq(M.ID)).asField();
        Field<BigDecimal> circulation = select(sum(signedQuantity(v.TIPO, i.QUANTIDADE)))
                .from(i)
                .join(v)
                .on(v.ID.eq(i.MOV_ID))
                .where(i.MATERIAL_ID.eq(M.ID))
                .and(PpeMovementDAO.holding(v))
                .asField();
        return List.of(
                M.ID,
                M.CODIGO,
                M.DESCRICAO,
                M.TIPO,
                M.CA,
                M.CA_VALIDADE,
                M.CA_SITUACAO,
                M.CA_FABRICANTE,
                M.CA_EQUIPAMENTO,
                M.TROCA_DIAS,
                M.VALOR_UNIT,
                M.ESTOQUE_MINIMO,
                M.MAX_REQUISICAO,
                M.CONTROLA_ESTOQUE,
                M.ATIVO,
                field(M.FOTO.isNotNull()).as("has_photo"),
                M.FOTO_ORIGEM,
                stock.as("stock"),
                circulation.as("circulation"));
    }

    /** delivered counts positive, the rest (returns, disposals by the employee) negative */
    static Field<Integer> signedQuantity(Field<String> type, Field<Integer> quantity) {
        return when(type.eq(PpeMovementType.DELIVERY.dbValue()), quantity).otherwise(quantity.neg());
    }

    private static MaterialRow material(Record r) {
        return new MaterialRow(
                r.get(M.ID),
                r.get(M.CODIGO),
                r.get(M.DESCRICAO),
                r.get(M.TIPO),
                r.get(M.CA),
                r.get(M.CA_VALIDADE),
                r.get(M.CA_SITUACAO),
                r.get(M.CA_FABRICANTE),
                r.get(M.CA_EQUIPAMENTO),
                r.get(M.TROCA_DIAS),
                r.get(M.VALOR_UNIT),
                r.get(M.ESTOQUE_MINIMO),
                r.get(M.MAX_REQUISICAO),
                Boolean.TRUE.equals(r.get(M.CONTROLA_ESTOQUE)),
                Boolean.TRUE.equals(r.get(M.ATIVO)),
                Boolean.TRUE.equals(r.get("has_photo", Boolean.class)),
                r.get(M.FOTO_ORIGEM),
                intOf(r.get("stock", BigDecimal.class)),
                intOf(r.get("circulation", BigDecimal.class)));
    }

    static int intOf(BigDecimal v) {
        return v == null ? 0 : v.intValue();
    }

    /** active materials (all = also the inactive ones), by description */
    public List<MaterialRow> materials(boolean all) {
        return tenant.dsl()
                .select(materialFields())
                .from(M)
                .where(all ? DSL.noCondition() : M.ATIVO.isTrue())
                .orderBy(M.DESCRICAO)
                .fetch(PpeDAO::material);
    }

    public MaterialRow material(int id) {
        return tenant.dsl().select(materialFields()).from(M).where(M.ID.eq(id)).fetchOne(PpeDAO::material);
    }

    public List<MaterialRow> materialsByIds(Collection<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        return tenant.dsl().select(materialFields()).from(M).where(M.ID.in(ids)).fetch(PpeDAO::material);
    }

    /** quantity of each material in each warehouse: material id -> warehouse code -> quantity */
    public Map<Integer, Map<String, Integer>> stockByMaterial(Collection<Integer> materialIds) {
        var e = EPI_ESTOQUE_API;
        Map<Integer, Map<String, Integer>> out = new LinkedHashMap<>();
        tenant.dsl()
                .select(e.MATERIAL_ID, e.ALMOX, e.QUANTIDADE)
                .from(e)
                .where(materialIds == null ? DSL.noCondition() : e.MATERIAL_ID.in(materialIds))
                .fetch()
                .forEach(r ->
                        out.computeIfAbsent(r.value1(), k -> new TreeMap<>()).put(r.value2(), r.value3()));
        return out;
    }

    public List<MaterialStockDTO> materialStock(int id) {
        var e = EPI_ESTOQUE_API;
        var a = EPI_ALMOX_API;
        return tenant.dsl()
                .select(e.ALMOX, a.DESCRICAO, e.QUANTIDADE, e.LOCALIZACAO)
                .from(e)
                .join(a)
                .on(a.CODIGO.eq(e.ALMOX))
                .where(e.MATERIAL_ID.eq(id))
                .orderBy(e.ALMOX)
                .fetch(r -> new MaterialStockDTO(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the photo of a material (onlyActive = an inactive material has none) */
    public Photo materialPhoto(int id, boolean onlyActive) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .select(m.FOTO, m.FOTO_TIPO)
                .from(m)
                .where(m.ID.eq(id))
                .and(onlyActive ? m.ATIVO.isTrue() : DSL.noCondition())
                .fetchOne(r -> new Photo(r.value1(), r.value2()));
    }

    public boolean otherMaterialWithCode(String code, int id) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl().fetchExists(m, m.CODIGO.eq(code).and(m.ID.ne(id)));
    }

    public int insertMaterial(MaterialValues v) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .insertInto(m)
                .set(materialColumns(v))
                .returningResult(m.ID)
                .fetchOne(m.ID);
    }

    /** false when the material does not exist */
    public boolean updateMaterial(int id, MaterialValues v) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                        .update(m)
                        .set(materialColumns(v))
                        .set(m.ATUALIZADO_EM, currentOffsetDateTime())
                        .where(m.ID.eq(id))
                        .execute()
                > 0;
    }

    private static Map<Field<?>, Object> materialColumns(MaterialValues v) {
        var m = EPI_MATERIAL_API;
        Map<Field<?>, Object> c = new LinkedHashMap<>();
        c.put(m.CODIGO, v.code());
        c.put(m.DESCRICAO, v.description());
        c.put(m.TIPO, v.type());
        c.put(m.CA, v.caNumber());
        c.put(m.CA_VALIDADE, v.caValidUntil());
        c.put(m.CA_SITUACAO, v.caStatus());
        c.put(m.CA_FABRICANTE, v.caManufacturer());
        c.put(m.CA_EQUIPAMENTO, v.caEquipment());
        c.put(m.CA_DESCRICAO, v.caDescription());
        c.put(m.CA_CONFERIDO_EM, v.caCheckedAt());
        c.put(m.TROCA_DIAS, v.replacementDays());
        c.put(m.VALOR_UNIT, v.unitPrice());
        c.put(m.ESTOQUE_MINIMO, v.minimumStock());
        c.put(m.MAX_REQUISICAO, v.maxRequest());
        c.put(m.CONTROLA_ESTOQUE, v.controlsStock());
        c.put(m.ATIVO, v.active());
        return c;
    }

    /** the CA of a material; null when the material does not exist ("" = no CA) */
    public String materialCa(int id) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .select(coalesce(m.CA, inline("")))
                .from(m)
                .where(m.ID.eq(id))
                .fetchOne(0, String.class);
    }

    /** the CA and its saved validity of a material */
    public record MaterialCa(String caNumber, LocalDate caValidUntil) {}

    public MaterialCa materialCaValidity(int id) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .select(m.CA, m.CA_VALIDADE)
                .from(m)
                .where(m.ID.eq(id))
                .fetchOne(r -> new MaterialCa(r.value1(), r.value2()));
    }

    public void saveMaterialPhoto(int id, byte[] bytes, String contentType, String source) {
        var m = EPI_MATERIAL_API;
        tenant.dsl()
                .update(m)
                .set(m.FOTO, bytes)
                .set(m.FOTO_TIPO, contentType)
                .set(m.FOTO_ORIGEM, source)
                .set(m.ATUALIZADO_EM, currentOffsetDateTime())
                .where(m.ID.eq(id))
                .execute();
    }

    /** id, active, unit price of the materials asked (to validate a movement) */
    public record MaterialState(int id, boolean active, BigDecimal unitPrice, boolean controlsStock) {}

    public Map<Integer, MaterialState> materialStates(Collection<Integer> ids) {
        var m = EPI_MATERIAL_API;
        Map<Integer, MaterialState> out = new LinkedHashMap<>();
        if (ids.isEmpty()) return out;
        tenant.dsl()
                .select(m.ID, m.ATIVO, m.VALOR_UNIT, m.CONTROLA_ESTOQUE)
                .from(m)
                .where(m.ID.in(ids))
                .fetch()
                .forEach(r -> out.put(
                        r.value1(),
                        new MaterialState(
                                r.value1(),
                                Boolean.TRUE.equals(r.value2()),
                                r.value3(),
                                Boolean.TRUE.equals(r.value4()))));
        return out;
    }

    /* ======================================================================= job titles, profiles */

    public List<JobTitleDTO> jobTitles() {
        var c = HS_TB_01160.as("c");
        var p = HS_TB_01170.as("p");
        var pc = EPI_PERFIL_CARGO_API.as("pc");
        var pf = EPI_PERFIL_API.as("pf");
        Field<Integer> people = field(selectCount()
                .from(p)
                .where(p.FK_CARG_HS_TB_01170.eq(c.PK_ID_01160))
                .and(PersonConditions.activePerson(p)));
        Field<String> profiles = field(select(stringAgg(pf.DESCRICAO, ", ").orderBy(pf.DESCRICAO))
                .from(pc)
                .join(pf)
                .on(pf.ID.eq(pc.PERFIL_ID))
                .where(pc.CARGO_ID.eq(c.PK_ID_01160)));
        return tenant.dsl()
                .select(c.PK_ID_01160, c.CD_COD_01160, c.DS_DESC_01160, people, profiles)
                .from(c)
                .where(coalesce(c.CK_EXCL_01160, inline(false)).isFalse())
                .orderBy(c.DS_DESC_01160)
                .fetch(r -> new JobTitleDTO(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** a profile row */
    public record ProfileRow(int id, String code, String description, boolean active) {}

    public List<ProfileRow> profiles() {
        var p = EPI_PERFIL_API;
        return tenant.dsl()
                .select(p.ID, p.CODIGO, p.DESCRICAO, p.ATIVO)
                .from(p)
                .orderBy(p.DESCRICAO)
                .fetch(r -> new ProfileRow(r.value1(), r.value2(), r.value3(), Boolean.TRUE.equals(r.value4())));
    }

    public List<ProfileMaterialDTO> profileMaterials() {
        var pm = EPI_PERFIL_MATERIAL_API;
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .select(pm.PERFIL_ID, pm.MATERIAL_ID, pm.QUANTIDADE, pm.TROCA_DIAS, m.DESCRICAO, m.CA)
                .from(pm)
                .join(m)
                .on(m.ID.eq(pm.MATERIAL_ID))
                .orderBy(m.DESCRICAO)
                .fetch(r ->
                        new ProfileMaterialDTO(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    public List<ProfileJobTitleDTO> profileJobTitles() {
        var pc = EPI_PERFIL_CARGO_API;
        var c = HS_TB_01160;
        return tenant.dsl()
                .select(pc.PERFIL_ID, pc.CARGO_ID, c.DS_DESC_01160)
                .from(pc)
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(pc.CARGO_ID))
                .fetch(r -> new ProfileJobTitleDTO(r.value1(), r.value2(), r.value3()));
    }

    public boolean otherProfileWithCode(String code, int id) {
        var p = EPI_PERFIL_API;
        return tenant.dsl().fetchExists(p, p.CODIGO.eq(code).and(p.ID.ne(id)));
    }

    /** false when the profile does not exist */
    public boolean updateProfile(int id, String code, String description, boolean active) {
        var p = EPI_PERFIL_API;
        return tenant.dsl()
                        .update(p)
                        .set(p.CODIGO, code)
                        .set(p.DESCRICAO, description)
                        .set(p.ATIVO, active)
                        .where(p.ID.eq(id))
                        .execute()
                > 0;
    }

    public int insertProfile(String code, String description) {
        var p = EPI_PERFIL_API;
        return tenant.dsl()
                .insertInto(p)
                .set(p.CODIGO, code)
                .set(p.DESCRICAO, description)
                .returningResult(p.ID)
                .fetchOne(p.ID);
    }

    public void deleteProfileMaterials(int profileId) {
        var pm = EPI_PERFIL_MATERIAL_API;
        tenant.dsl().deleteFrom(pm).where(pm.PERFIL_ID.eq(profileId)).execute();
    }

    public void insertProfileMaterial(int profileId, int materialId, int quantity, Integer replacementDays) {
        var pm = EPI_PERFIL_MATERIAL_API;
        tenant.dsl()
                .insertInto(pm)
                .set(pm.PERFIL_ID, profileId)
                .set(pm.MATERIAL_ID, materialId)
                .set(pm.QUANTIDADE, quantity)
                .set(pm.TROCA_DIAS, replacementDays)
                .onConflictDoNothing()
                .execute();
    }

    public void deleteProfileJobTitles(int profileId) {
        var pc = EPI_PERFIL_CARGO_API;
        tenant.dsl().deleteFrom(pc).where(pc.PERFIL_ID.eq(profileId)).execute();
    }

    public void insertProfileJobTitle(int profileId, int jobTitleId) {
        var pc = EPI_PERFIL_CARGO_API;
        tenant.dsl()
                .insertInto(pc)
                .set(pc.PERFIL_ID, profileId)
                .set(pc.CARGO_ID, jobTitleId)
                .onConflictDoNothing()
                .execute();
    }

    /** the materials the active profiles of the person's job title ask for */
    public List<ProfileItemDTO> personProfile(int personId) {
        var p = HS_TB_01170.as("p");
        var pc = EPI_PERFIL_CARGO_API.as("pc");
        var pf = EPI_PERFIL_API.as("pf");
        var pm = EPI_PERFIL_MATERIAL_API.as("pm");
        var m = EPI_MATERIAL_API.as("pm_m");
        return tenant.dsl()
                .select(
                        pm.MATERIAL_ID,
                        max(pm.QUANTIDADE),
                        min(coalesce(pm.TROCA_DIAS, m.TROCA_DIAS)),
                        DSL.stringAggDistinct(pf.DESCRICAO, ", ").orderBy(pf.DESCRICAO))
                .from(p)
                .join(pc)
                .on(pc.CARGO_ID.eq(p.FK_CARG_HS_TB_01170))
                .join(pf)
                .on(pf.ID.eq(pc.PERFIL_ID).and(pf.ATIVO.isTrue()))
                .join(pm)
                .on(pm.PERFIL_ID.eq(pf.ID))
                .join(m)
                .on(m.ID.eq(pm.MATERIAL_ID).and(m.ATIVO.isTrue()))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .groupBy(pm.MATERIAL_ID)
                .fetch(r -> new ProfileItemDTO(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /* ======================================================================= warehouses, reasons, settings */

    public List<WarehouseDTO> warehouses() {
        var a = EPI_ALMOX_API;
        return tenant.dsl()
                .select(a.CODIGO, a.DESCRICAO, a.ATIVO)
                .from(a)
                .orderBy(a.DESCRICAO)
                .fetch(r -> new WarehouseDTO(r.value1(), r.value2(), Boolean.TRUE.equals(r.value3())));
    }

    public List<ReasonDTO> reasons() {
        var mo = EPI_MOTIVO_API;
        return tenant.dsl()
                .select(mo.ID, mo.CODIGO, mo.DESCRICAO, mo.TIPO, mo.VOLTA_ESTOQUE, mo.ATIVO)
                .from(mo)
                .orderBy(mo.TIPO, mo.CODIGO)
                .fetch(r -> new ReasonDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Boolean.TRUE.equals(r.value5()),
                        Boolean.TRUE.equals(r.value6())));
    }

    /** the settings row; null when it does not exist */
    public PpeSettingsDTO settings() {
        var s = EPI_PARAM_API;
        return tenant.dsl()
                .select(
                        s.TEXTO_ENTREGA,
                        s.TEXTO_DEVOLUCAO,
                        s.TEXTO_TRANSPORTE,
                        s.TEXTO_DESCARTE,
                        s.DIAS_ALERTA_CA,
                        s.DIAS_ALERTA_TROCA,
                        s.BLOQUEIA_SEM_ESTOQUE)
                .from(s)
                .where(s.ID.isTrue())
                .fetchOne(r -> new PpeSettingsDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        Boolean.TRUE.equals(r.value7())));
    }

    public void saveWarehouse(String code, String description, boolean active) {
        var a = EPI_ALMOX_API;
        tenant.dsl()
                .insertInto(a)
                .set(a.CODIGO, code)
                .set(a.DESCRICAO, description)
                .set(a.ATIVO, active)
                .onConflict(a.CODIGO)
                .doUpdate()
                .set(a.DESCRICAO, description)
                .set(a.ATIVO, active)
                .execute();
    }

    /** a null text goes back to the column default (the default term text, migration V40) */
    public void saveSettings(PpeSettingsDTO v) {
        var s = EPI_PARAM_API;
        tenant.dsl()
                .update(s)
                .set(s.TEXTO_ENTREGA, textOrDefault(s.TEXTO_ENTREGA, v.deliveryText()))
                .set(s.TEXTO_DEVOLUCAO, textOrDefault(s.TEXTO_DEVOLUCAO, v.returnText()))
                .set(s.TEXTO_TRANSPORTE, textOrDefault(s.TEXTO_TRANSPORTE, v.transferText()))
                .set(s.TEXTO_DESCARTE, textOrDefault(s.TEXTO_DESCARTE, v.disposalText()))
                .set(s.DIAS_ALERTA_CA, v.caAlertDays())
                .set(s.DIAS_ALERTA_TROCA, v.replacementAlertDays())
                .set(s.BLOQUEIA_SEM_ESTOQUE, v.blocksWithoutStock())
                .where(s.ID.isTrue())
                .execute();
    }

    private static Field<String> textOrDefault(Field<String> column, String text) {
        return text == null ? defaultValue(column) : DSL.val(text, column);
    }

    /** the warehouse exists (onlyActive = and is active); its name, or null */
    public String warehouseName(String code, boolean onlyActive) {
        var a = EPI_ALMOX_API;
        return tenant.dsl()
                .select(a.DESCRICAO)
                .from(a)
                .where(a.CODIGO.eq(code))
                .and(onlyActive ? a.ATIVO.isTrue() : DSL.noCondition())
                .fetchOne(a.DESCRICAO);
    }

    /** the first active reason of a kind, by code (skip = how many to skip, as the legacy OFFSET) */
    public Integer defaultReason(int type, int skip) {
        var mo = EPI_MOTIVO_API;
        return tenant.dsl()
                .select(mo.ID)
                .from(mo)
                .where(mo.TIPO.eq(type))
                .and(mo.ATIVO.isTrue())
                .orderBy(mo.CODIGO)
                .offset(skip)
                .limit(1)
                .fetchOne(mo.ID);
    }

    /* ======================================================================= stock */

    /** quantity of a material in a warehouse; null without the row */
    public Integer stockQuantity(String warehouse, int materialId, boolean lock) {
        var e = EPI_ESTOQUE_API;
        var q = tenant.dsl()
                .select(e.QUANTIDADE)
                .from(e)
                .where(e.ALMOX.eq(warehouse))
                .and(e.MATERIAL_ID.eq(materialId));
        return lock ? q.forUpdate().fetchOne(e.QUANTIDADE) : q.fetchOne(e.QUANTIDADE);
    }

    public void setUnitPrice(int materialId, BigDecimal value) {
        var m = EPI_MATERIAL_API;
        tenant.dsl()
                .update(m)
                .set(m.VALOR_UNIT, value)
                .where(m.ID.eq(materialId))
                .execute();
    }

    public StockControl stockControl(int materialId) {
        var m = EPI_MATERIAL_API;
        return tenant.dsl()
                .select(m.DESCRICAO, m.CONTROLA_ESTOQUE)
                .from(m)
                .where(m.ID.eq(materialId))
                .fetchOne(r -> new StockControl(r.value1(), Boolean.TRUE.equals(r.value2())));
    }

    public void insertStockRowIfMissing(String warehouse, int materialId) {
        var e = EPI_ESTOQUE_API;
        tenant.dsl()
                .insertInto(e)
                .set(e.ALMOX, warehouse)
                .set(e.MATERIAL_ID, materialId)
                .set(e.QUANTIDADE, 0)
                .onConflictDoNothing()
                .execute();
    }

    /** adds delta to the stock row and returns the new quantity */
    public int addStock(String warehouse, int materialId, int delta) {
        var e = EPI_ESTOQUE_API;
        Integer q = tenant.dsl()
                .update(e)
                .set(e.QUANTIDADE, e.QUANTIDADE.plus(delta))
                .where(e.ALMOX.eq(warehouse))
                .and(e.MATERIAL_ID.eq(materialId))
                .returningResult(e.QUANTIDADE)
                .fetchOne(e.QUANTIDADE);
        return q == null ? 0 : q;
    }

    /** a stock transaction row */
    public record Transaction(
            int materialId,
            String warehouse,
            String destinationWarehouse,
            String type,
            int quantity,
            String user,
            Integer movementId,
            String notes) {}

    public void insertTransaction(Transaction t) {
        var x = EPI_TRANSACAO_API;
        tenant.dsl()
                .insertInto(x)
                .set(x.MATERIAL_ID, t.materialId())
                .set(x.ALMOX, t.warehouse())
                .set(x.ALMOX_DESTINO, t.destinationWarehouse())
                .set(x.TIPO, t.type())
                .set(x.QUANTIDADE, t.quantity())
                .set(x.USUARIO, t.user())
                .set(x.MOV_ID, t.movementId())
                .set(x.OBS, t.notes())
                .execute();
    }

    /* ======================================================================= employees */

    private static Field<Boolean> hasFace(Field<Integer> personId) {
        var f = FACES.as("hf");
        return field(exists(selectOne()
                .from(f)
                .where(f.FK_ID_HS_TB_01170.eq(personId.cast(SQLDataType.VARCHAR)))
                .and(f.FACE_DESCRIPTOR.isNotNull())));
    }

    /** active employees of the caller's companies by name (part) or badge (exact); at most 40 */
    public List<EmployeeSummaryDTO> employees(String q, List<Integer> companyIds) {
        var p = HS_TB_01170.as("p");
        var c = HS_TB_01160.as("c");
        var e = HS_TB_01050.as("e");
        Condition search = q.isEmpty() ? DSL.noCondition() : nameOrBadge(p, q);
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        c.DS_DESC_01160,
                        e.DS_RZ_TB_01050,
                        hasFace(p.PK_ID_HS_TB_01170))
                .from(p)
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .and(search)
                .orderBy(p.DS_NOME_HS_TB_01170)
                .limit(PpeRules.EMPLOYEES_LIMIT)
                .fetch(r -> new EmployeeSummaryDTO(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), Boolean.TRUE.equals(r.value6())));
    }

    /** name ILIKE %q% (binary collation, as the legacy query) or the badge as text equal to q */
    static Condition nameOrBadge(com.projecterp.ponto.jooq.entities.tenant.tables.HsTb_01170 p, String q) {
        return p.DS_NOME_HS_TB_01170
                .collate(DSL.collation(DSL.name("C")))
                .likeIgnoreCase("%" + q + "%")
                .or(p.NM_CODCH_HS_TB_01170.cast(SQLDataType.VARCHAR).eq(q));
    }

    /** a person (also deleted/dismissed ones) with company and job title; null when it does not exist */
    public PersonRow person(int personId) {
        var p = HS_TB_01170.as("p");
        var c = HS_TB_01160.as("c");
        var e = HS_TB_01050.as("e");
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        c.DS_DESC_01160,
                        p.FK_CARG_HS_TB_01170,
                        e.DS_RZ_TB_01050,
                        p.FK_EMPR_HS_TB_01170)
                .from(p)
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new PersonRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6(), r.value7()));
    }

    /** the company of a person (companyId null = without company) */
    public record PersonCompany(Integer companyId) {}

    /** the company of a person; onlyNotDeleted = a deleted person counts as missing; empty when missing */
    public Optional<PersonCompany> personCompany(int personId, boolean onlyNotDeleted) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.FK_EMPR_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .and(onlyNotDeleted ? coalesce(p.CK_EXCL_01170, inline(false)).isFalse() : DSL.noCondition())
                .fetchOptional()
                .map(r -> new PersonCompany(r.value1()));
    }

    public boolean hasFace(int personId) {
        var f = FACES;
        return tenant.dsl()
                .fetchExists(f, f.FK_ID_HS_TB_01170.eq(String.valueOf(personId)).and(f.FACE_DESCRIPTOR.isNotNull()));
    }

    /* ======================================================================= faces (term confirmation) */

    /** the CPF (11 digits) of the person's document row; null without one */
    public String cpfOf(int personId) {
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(PersonConditions.cpfKey(d.DS_CPF_NUMERO))
                .from(d)
                .where(d.FK_ID_TB_01170.eq(personId))
                .limit(1)
                .fetchOne(0, String.class);
    }

    /** the face descriptors (json) of the person and, in the dual link, of the links with the same CPF */
    public List<String> faceDescriptors(int personId, String cpf) {
        var fc = FACES.as("fc");
        var p = HS_TB_01170.as("p");
        var d = HS_TB_01175.as("d");
        Condition sameCpf = cpf != null && cpf.length() == 11
                ? coalesce(p.CK_DPLV_HS_TB_01170, inline(false))
                        .isTrue()
                        .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpf))
                : DSL.falseCondition();
        return tenant.dsl()
                .select(fc.FACE_DESCRIPTOR)
                .from(fc)
                .where(fc.FACE_DESCRIPTOR.isNotNull())
                .and(fc.FK_ID_HS_TB_01170.in(select(p.PK_ID_HS_TB_01170.cast(SQLDataType.VARCHAR))
                        .from(p)
                        .leftJoin(d)
                        .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                        .where(p.PK_ID_HS_TB_01170.eq(personId).or(sameCpf))))
                .fetch(fc.FACE_DESCRIPTOR);
    }

    /** the face of another person of the tenant (json descriptors) */
    public record OtherFace(String personId, String name, String descriptors) {}

    /** faces of the OTHER people (not deleted), without the person and, in the dual link, the links of the same CPF */
    public List<OtherFace> othersFaces(int personId, String cpf) {
        var fc = FACES.as("fc");
        var p = HS_TB_01170.as("p");
        var d = HS_TB_01175.as("d");
        Condition sameCpf = cpf != null && cpf.length() == 11
                ? coalesce(p.CK_DPLV_HS_TB_01170, inline(false))
                        .isTrue()
                        .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpf))
                : DSL.falseCondition();
        return tenant.dsl()
                .select(fc.FK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, fc.FACE_DESCRIPTOR)
                .from(fc)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.cast(SQLDataType.VARCHAR).eq(fc.FK_ID_HS_TB_01170))
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(fc.FACE_DESCRIPTOR.isNotNull())
                .and(fc.FK_ID_HS_TB_01170.ne(String.valueOf(personId)))
                .and(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .andNot(sameCpf)
                .fetch(r -> new OtherFace(r.value1(), r.value2(), r.value3()));
    }

    /** the registered face photo (base64, maybe a data URL); null without one */
    public String registeredFace(int personId) {
        var f = FACES;
        return tenant.dsl()
                .select(f.IMG_BS_64)
                .from(f)
                .where(f.FK_ID_HS_TB_01170.eq(String.valueOf(personId)))
                .limit(1)
                .fetchOne(f.IMG_BS_64);
    }

    /* ======================================================================= materials managers */

    /** the name of a materials manager; null when the person is not one */
    public String managerName(int personId) {
        var g = EPI_GESTOR_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170)
                .from(g)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(g.PK))
                .where(g.PK.eq(personId))
                .fetchOne(p.DS_NOME_HS_TB_01170);
    }

    public boolean isManager(int personId) {
        var g = EPI_GESTOR_API;
        return tenant.dsl().fetchExists(g, g.PK.eq(personId));
    }

    public void addManager(int personId, String grantedBy) {
        var g = EPI_GESTOR_API;
        tenant.dsl()
                .insertInto(g)
                .set(g.PK, personId)
                .set(g.POR, grantedBy)
                .onConflict(g.PK)
                .doNothing()
                .execute();
    }

    public void removeManager(int personId) {
        var g = EPI_GESTOR_API;
        tenant.dsl().deleteFrom(g).where(g.PK.eq(personId)).execute();
    }

    public List<ManagerDTO> managers() {
        var g = EPI_GESTOR_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(g.PK, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, g.DESDE, g.POR)
                .from(g)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(g.PK))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new ManagerDTO(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }
}

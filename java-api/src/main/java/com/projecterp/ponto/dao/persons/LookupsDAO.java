package com.projecterp.ponto.dao.persons;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01080;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01090;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01130;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01150;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01210;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01400;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.trim;
import static org.jooq.impl.DSL.upper;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.LookupItemDTO;
import com.projecterp.ponto.enums.JustificationType;
import com.projecterp.ponto.enums.LookupType;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

/*
 * The lists of the person registration form (companies, departments, cost centers, job titles, schedules, parameters,
 * calendars, tolerances, locations) and the justifications (hs_tb_01210 punch, hs_tb_01180 allowance) of the session's
 * tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class LookupsDAO {
    /** fk_idu of the justification tables: the Saturno user that owns the row (the API has no Saturno user) */
    private static final int SATURNO_OWNER = 1;

    private final TenantDsl tenant;

    /** a list: table, id, code, label and the "excluded" flag (null = no flag) */
    private record ListTable(
            Table<Record> table, Field<Integer> id, Field<?> code, Field<String> label, Field<Boolean> excluded) {}

    private static ListTable table(LookupType type) {
        return switch (type) {
            case COMPANIES ->
                new ListTable(
                        HS_TB_01050,
                        HS_TB_01050.PK_ID_TB_01050,
                        HS_TB_01050.CD_COD_TB_01050,
                        HS_TB_01050.DS_RZ_TB_01050,
                        HS_TB_01050.CK_EXC_TB_01050);
            case DEPARTMENTS ->
                new ListTable(
                        HS_TB_01060,
                        HS_TB_01060.PK_ID_TB_01060,
                        HS_TB_01060.CD_COD_TB_01060,
                        HS_TB_01060.DS_DES_TB_01060,
                        HS_TB_01060.CK_EXCL_TB_01060);
            case COST_CENTERS ->
                new ListTable(
                        HS_TB_01150,
                        HS_TB_01150.PK_ID_01150,
                        HS_TB_01150.CD_COD_01150,
                        HS_TB_01150.DS_DESC_01150,
                        HS_TB_01150.CK_EXCL_01150);
            case JOB_TITLES ->
                new ListTable(
                        HS_TB_01160,
                        HS_TB_01160.PK_ID_01160,
                        HS_TB_01160.CD_COD_01160,
                        HS_TB_01160.DS_DESC_01160,
                        HS_TB_01160.CK_EXCL_01160);
            case SCHEDULES ->
                new ListTable(
                        HS_TB_01140,
                        HS_TB_01140.PK_ID_01140,
                        HS_TB_01140.CD_CODIGO,
                        HS_TB_01140.DS_DESCRICAO,
                        HS_TB_01140.CK_EXCLUIDO);
            case PARAMETERS ->
                new ListTable(
                        HS_TB_01120,
                        HS_TB_01120.PK_ID_01120,
                        HS_TB_01120.CD_COD_01120,
                        HS_TB_01120.DS_DESC_01120,
                        HS_TB_01120.CK_EXCL_01120);
            case CALENDARS ->
                new ListTable(
                        HS_TB_01130,
                        HS_TB_01130.PK_ID_01130,
                        HS_TB_01130.CD_COD_01130,
                        HS_TB_01130.DS_DESC_01130,
                        null);
            case LATE_TOLERANCES ->
                new ListTable(
                        HS_TB_01090,
                        HS_TB_01090.PK_ID_01090,
                        HS_TB_01090.CD_COD_01090,
                        HS_TB_01090.DS_DESC_01090,
                        HS_TB_01090.CK_EXCL_01090);
            case OVERTIME_TOLERANCES ->
                new ListTable(
                        HS_TB_01080,
                        HS_TB_01080.PK_ID_01080,
                        HS_TB_01080.CD_COD_01080,
                        HS_TB_01080.DS_DESC_01080,
                        HS_TB_01080.CK_EXCL_01080);
            case LOCATIONS ->
                new ListTable(
                        HS_TB_01400,
                        HS_TB_01400.PK_ID_TB_01400,
                        HS_TB_01400.CD_CODIGO,
                        HS_TB_01400.DS_DESCRICAO,
                        HS_TB_01400.CK_EXCLUIDO);
        };
    }

    private static Condition notExcluded(Field<Boolean> excluded) {
        return excluded == null
                ? noCondition()
                : coalesce(excluded, inline(false)).isFalse();
    }

    private List<LookupItemDTO> items(ListTable t, Condition extra) {
        return tenant.dsl()
                .select(t.id(), t.code(), t.label())
                .from(t.table())
                .where(notExcluded(t.excluded()))
                .and(extra)
                .orderBy(t.label())
                .fetch(r -> new LookupItemDTO(r.value1(), codeText(r.value2()), r.value3()));
    }

    private static String codeText(Object code) {
        return code == null ? null : String.valueOf(code);
    }

    /** the companies not deleted, limited to the caller's companies (null = all) */
    public List<LookupItemDTO> companies(Collection<Integer> companyIds) {
        return items(
                table(LookupType.COMPANIES),
                companyIds == null ? noCondition() : HS_TB_01050.PK_ID_TB_01050.in(companyIds));
    }

    public List<LookupItemDTO> list(LookupType type) {
        return items(table(type), noCondition());
    }

    /** the id of the first item (not deleted) with this code; null when there is none */
    public Integer idByCode(LookupType type, int code) {
        ListTable t = table(type);
        Condition byCode = t.code().getType() == String.class
                ? t.code().cast(String.class).eq(String.valueOf(code))
                : t.code().cast(Integer.class).eq(code);
        return tenant.dsl()
                .select(t.id())
                .from(t.table())
                .where(byCode)
                .and(notExcluded(t.excluded()))
                .orderBy(t.id())
                .limit(1)
                .fetchOne(t.id());
    }

    /** adds an item to a list that can be created from the person form; returns the id */
    public Integer insert(LookupType type, int code, String description) {
        var d = tenant.dsl();
        return switch (type) {
            case DEPARTMENTS ->
                d.insertInto(HS_TB_01060)
                        .set(HS_TB_01060.CD_COD_TB_01060, String.valueOf(code))
                        .set(HS_TB_01060.DS_DES_TB_01060, description)
                        .set(HS_TB_01060.CK_EXCL_TB_01060, false)
                        .set(HS_TB_01060.CK_TDE_TB_01060, true)
                        .set(HS_TB_01060.DT_CRI_TB_01060, currentLocalDateTime())
                        .returningResult(HS_TB_01060.PK_ID_TB_01060)
                        .fetchOne(HS_TB_01060.PK_ID_TB_01060);
            case COST_CENTERS ->
                d.insertInto(HS_TB_01150)
                        .set(HS_TB_01150.CD_COD_01150, String.valueOf(code))
                        .set(HS_TB_01150.DS_DESC_01150, description)
                        .set(HS_TB_01150.CK_EXCL_01150, false)
                        .set(HS_TB_01150.DT_CRIC_01150, currentLocalDateTime())
                        .returningResult(HS_TB_01150.PK_ID_01150)
                        .fetchOne(HS_TB_01150.PK_ID_01150);
            case JOB_TITLES ->
                d.insertInto(HS_TB_01160)
                        .set(HS_TB_01160.CD_COD_01160, code)
                        .set(HS_TB_01160.DS_DESC_01160, description)
                        .set(HS_TB_01160.CK_EXCL_01160, false)
                        .set(HS_TB_01160.DT_CRIC_01160, currentLocalDateTime())
                        .returningResult(HS_TB_01160.PK_ID_01160)
                        .fetchOne(HS_TB_01160.PK_ID_01160);
            case LATE_TOLERANCES ->
                d.insertInto(HS_TB_01090)
                        .set(HS_TB_01090.CD_COD_01090, code)
                        .set(HS_TB_01090.DS_DESC_01090, description)
                        .set(HS_TB_01090.CK_EXCL_01090, false)
                        .set(HS_TB_01090.DT_CRIC_01090, currentLocalDateTime())
                        .returningResult(HS_TB_01090.PK_ID_01090)
                        .fetchOne(HS_TB_01090.PK_ID_01090);
            case OVERTIME_TOLERANCES ->
                d.insertInto(HS_TB_01080)
                        .set(HS_TB_01080.CD_COD_01080, code)
                        .set(HS_TB_01080.DS_DESC_01080, description)
                        .set(HS_TB_01080.CK_EXCL_01080, false)
                        .set(HS_TB_01080.DT_CRIC_01080, currentLocalDateTime())
                        .returningResult(HS_TB_01080.PK_ID_01080)
                        .fetchOne(HS_TB_01080.PK_ID_01080);
            case CALENDARS ->
                d.insertInto(HS_TB_01130)
                        .set(HS_TB_01130.CD_COD_01130, code)
                        .set(HS_TB_01130.DS_DESC_01130, description)
                        .set(HS_TB_01130.DT_CRIC_01030, currentLocalDateTime())
                        .returningResult(HS_TB_01130.PK_ID_01130)
                        .fetchOne(HS_TB_01130.PK_ID_01130);
            case LOCATIONS ->
                d.insertInto(HS_TB_01400)
                        .set(HS_TB_01400.CD_CODIGO, code)
                        .set(HS_TB_01400.DS_DESCRICAO, description)
                        .set(HS_TB_01400.CK_EXCLUIDO, false)
                        .returningResult(HS_TB_01400.PK_ID_TB_01400)
                        .fetchOne(HS_TB_01400.PK_ID_TB_01400);
            case COMPANIES, SCHEDULES, PARAMETERS -> throw new IllegalArgumentException("not creatable here: " + type);
        };
    }

    /* ---------------- justifications ---------------- */

    /** a justification table: punch (hs_tb_01210) or allowance (hs_tb_01180) */
    private record JustTable(
            Table<Record> table,
            TableField<Record, Integer> id,
            TableField<Record, Integer> code,
            TableField<Record, String> description,
            TableField<Record, Boolean> excluded,
            TableField<Record, Integer> owner,
            TableField<Record, LocalDateTime> created) {}

    private static JustTable justTable(JustificationType type) {
        return type == JustificationType.PUNCH
                ? new JustTable(
                        HS_TB_01210,
                        HS_TB_01210.PK_ID_TB_01210,
                        HS_TB_01210.CD_COD_TB_01210,
                        HS_TB_01210.DS_DESC_TB_01210,
                        HS_TB_01210.CK_EXCL_TB_01210,
                        HS_TB_01210.FK_IDU_TB_01300,
                        HS_TB_01210.DT_CRIC_01210)
                : new JustTable(
                        HS_TB_01180,
                        HS_TB_01180.PK_ID_HS_TB_01180,
                        HS_TB_01180.CD_COD_01180,
                        HS_TB_01180.DS_DESC_01180,
                        HS_TB_01180.CK_EXCL_HS_TB_01100,
                        HS_TB_01180.FK_IDU_HS_TB_01300,
                        HS_TB_01180.DT_CRIC_01180);
    }

    /** the justifications not deleted, by description */
    public List<JustificationDTO> justifications(JustificationType type) {
        JustTable t = justTable(type);
        return tenant.dsl()
                .select(t.id(), t.code(), t.description())
                .from(t.table())
                .where(notExcluded(t.excluded()))
                .orderBy(t.description())
                .fetch(r -> new JustificationDTO(r.value1(), r.value2(), r.value3()));
    }

    /** a justification not deleted with this description (upper case, trimmed) */
    public JustificationDTO findJustification(JustificationType type, String description) {
        JustTable t = justTable(type);
        return tenant.dsl()
                .select(t.id(), t.code(), t.description())
                .from(t.table())
                .where(notExcluded(t.excluded()))
                .and(upper(trim(t.description())).eq(description))
                .limit(1)
                .fetchOne(r -> new JustificationDTO(r.value1(), r.value2(), r.value3()));
    }

    public int nextJustificationCode(JustificationType type) {
        JustTable t = justTable(type);
        Integer n = tenant.dsl()
                .select(coalesce(max(t.code()), inline(0)).plus(1))
                .from(t.table())
                .fetchOne(0, Integer.class);
        return n == null ? 1 : n;
    }

    public Integer insertJustification(JustificationType type, String description, int code) {
        JustTable t = justTable(type);
        return tenant.dsl()
                .insertInto(t.table())
                .set(t.owner(), SATURNO_OWNER)
                .set(t.description(), description)
                .set(t.code(), code)
                .set(t.excluded(), false)
                .set(t.created(), currentLocalDateTime())
                .returningResult(t.id())
                .fetchOne(t.id());
    }

    /** renames a justification not deleted; false when there is none */
    public boolean updateJustification(JustificationType type, int id, String description) {
        JustTable t = justTable(type);
        return tenant.dsl()
                        .update(t.table())
                        .set(t.description(), description)
                        .where(t.id().eq(id))
                        .and(notExcluded(t.excluded()))
                        .execute()
                > 0;
    }

    /** only marks it deleted (what was already posted with it keeps showing the reason); false when there is none */
    public boolean deleteJustification(JustificationType type, int id) {
        JustTable t = justTable(type);
        return tenant.dsl()
                        .update(t.table())
                        .set(t.excluded(), true)
                        .where(t.id().eq(id))
                        .execute()
                > 0;
    }
}

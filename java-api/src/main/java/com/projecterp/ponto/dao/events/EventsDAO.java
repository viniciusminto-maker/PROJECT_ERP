package com.projecterp.ponto.dao.events;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EVENT_KINDS;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01101;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01102;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01191;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01340;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.currentSchema;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.lateral;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.or;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.trueCondition;

import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Events (hs_tb_01100) with their nature (hs_tb_01340) and the link to the summary/payroll event (hs_tb_01101 through
 * hs_tb_01102) in the session's tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class EventsDAO {
    /** fk_id_01030 / fk_usu_tb_01030: the Saturno user that owns the row; the API writes 1, as before (see ADR-004) */
    private static final int SATURNO_OWNER = 1;

    /** columns of hs_tb_01120 (parameters) that are NOT events */
    private static final Set<String> PARAMETER_NON_EVENT_COLUMNS =
            Set.of("pk_id_01120", "fk_id_01030", "fk_tdhex_hs_tb_01190", "fk_tnhex_hs_tb_01190");

    private final TenantDsl tenant;

    public record EventRow(
            Integer id,
            Integer code,
            String description,
            BigDecimal factor,
            String category,
            Integer summaryCode,
            String summary,
            Boolean payroll,
            Boolean generatesSummary) {}

    public record EventDetailRow(
            Integer id,
            Integer code,
            String description,
            BigDecimal factor,
            Boolean hourlyDsr,
            Boolean monthlyDsr,
            Boolean internDsr,
            Boolean teacherDsr,
            Boolean mirror,
            String mirrorText,
            Boolean web,
            Boolean monetary,
            Boolean medicalCertificate,
            String suggestionKind,
            String inconsistencyKind) {}

    public record SummaryRow(Integer id, Integer code, String description, Boolean generatesSummary, Boolean payroll) {}

    /** the values written on create/update (already validated) */
    public record EventValues(
            String description,
            int code,
            BigDecimal factor,
            boolean hourlyDsr,
            boolean monthlyDsr,
            boolean internDsr,
            boolean teacherDsr,
            boolean mirror,
            String mirrorText,
            boolean web,
            boolean monetary,
            boolean medicalCertificate) {}

    private static Condition notDeletedEvent() {
        return coalesce(HS_TB_01100.CH_EXCL_01100, inline(false)).isFalse();
    }

    private static Condition notDeleted(Field<Boolean> deleted) {
        return coalesce(deleted, inline(false)).isFalse();
    }

    public List<EventRow> list() {
        var e = HS_TB_01100;
        var c = lateral(select(HS_TB_01340.ST_TIPO_TB_01340)
                        .from(HS_TB_01340)
                        .where(HS_TB_01340.FK_IDEVEN_TB_01100.eq(e.PK_ID_01100))
                        .limit(1))
                .as("c");
        var x = HS_TB_01102.as("x");
        var r = HS_TB_01101.as("r");
        var s = lateral(select(r.CD_COD_TB_01101, r.DS_DESC_TB_01101, r.CK_FOLH_TB_01101, r.CK_RES_TB_01101)
                        .from(x)
                        .join(r)
                        .on(r.PK_ID_TB_01101.eq(x.FK_ID_TB_01101))
                        .where(x.FK_ID_TB_01100.eq(e.PK_ID_01100))
                        .and(notDeleted(r.CK_EXCL_TB_01101))
                        .limit(1))
                .as("s");
        return tenant.dsl()
                .select(
                        e.PK_ID_01100,
                        e.CD_COD_01100,
                        e.DS_DESC_01100,
                        e.NR_FTO_01100,
                        c.field(HS_TB_01340.ST_TIPO_TB_01340),
                        s.field(r.CD_COD_TB_01101),
                        s.field(r.DS_DESC_TB_01101),
                        s.field(r.CK_FOLH_TB_01101),
                        s.field(r.CK_RES_TB_01101))
                .from(e)
                .leftJoin(c)
                .on(trueCondition())
                .leftJoin(s)
                .on(trueCondition())
                .where(notDeletedEvent())
                .orderBy(e.CD_COD_01100)
                .fetch(q -> new EventRow(
                        q.value1(),
                        q.value2(),
                        q.value3(),
                        q.value4(),
                        q.value5(),
                        q.value6(),
                        q.value7(),
                        q.value8(),
                        q.value9()));
    }

    public EventDetailRow find(int id) {
        var e = HS_TB_01100;
        return tenant.dsl()
                .select(
                        e.PK_ID_01100,
                        e.CD_COD_01100,
                        e.DS_DESC_01100,
                        e.NR_FTO_01100,
                        e.CH_HOR_DSR_01100,
                        e.CH_MEN_DSR_01100,
                        e.CH_EST_DSR_01100,
                        e.CH_PRF_DSR_01100,
                        e.CK_ESPELHO_HABILITA,
                        e.DS_ESPELHO_TEXTO,
                        e.CK_WEB_HABILITA,
                        e.CK_VERBA_MONETARIA,
                        e.FL_ATESTADO,
                        EVENT_KINDS.SUGGESTION_KIND,
                        EVENT_KINDS.INCONSISTENCY_KIND)
                .from(e)
                .leftJoin(EVENT_KINDS)
                .on(EVENT_KINDS.EVENT_ID.eq(e.PK_ID_01100))
                .where(e.PK_ID_01100.eq(id))
                .fetchOne(q -> new EventDetailRow(
                        q.value1(),
                        q.value2(),
                        q.value3(),
                        q.value4(),
                        q.value5(),
                        q.value6(),
                        q.value7(),
                        q.value8(),
                        q.value9(),
                        q.value10(),
                        q.value11(),
                        q.value12(),
                        q.value13(),
                        q.value14(),
                        q.value15()));
    }

    public boolean exists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01100, HS_TB_01100.PK_ID_01100.eq(id));
    }

    /** the nature code of the event; null when it has none */
    public String categoryOf(int id) {
        return tenant.dsl()
                .select(HS_TB_01340.ST_TIPO_TB_01340)
                .from(HS_TB_01340)
                .where(HS_TB_01340.FK_IDEVEN_TB_01100.eq(id))
                .limit(1)
                .fetchOne(HS_TB_01340.ST_TIPO_TB_01340);
    }

    /** the summary/payroll event linked to the event; null when there is none */
    public Integer summaryOf(int id) {
        return tenant.dsl()
                .select(HS_TB_01102.FK_ID_TB_01101)
                .from(HS_TB_01102)
                .where(HS_TB_01102.FK_ID_TB_01100.eq(id))
                .limit(1)
                .fetchOne(HS_TB_01102.FK_ID_TB_01101);
    }

    public List<SummaryRow> summaries() {
        var r = HS_TB_01101;
        return tenant.dsl()
                .select(r.PK_ID_TB_01101, r.CD_COD_TB_01101, r.DS_DESC_TB_01101, r.CK_RES_TB_01101, r.CK_FOLH_TB_01101)
                .from(r)
                .where(notDeleted(r.CK_EXCL_TB_01101))
                .orderBy(r.CD_COD_TB_01101)
                .fetch(q -> new SummaryRow(q.value1(), q.value2(), q.value3(), q.value4(), q.value5()));
    }

    /* ---------- summary/payroll event (hs_tb_01101) ---------- */
    public boolean summaryWithCode(int code, int exceptId) {
        var r = HS_TB_01101;
        return tenant.dsl()
                .fetchExists(
                        r,
                        r.CD_COD_TB_01101
                                .eq(code)
                                .and(notDeleted(r.CK_EXCL_TB_01101))
                                .and(r.PK_ID_TB_01101.ne(exceptId)));
    }

    public void updateSummary(int id, int code, String description, boolean generates, boolean payroll) {
        var r = HS_TB_01101;
        tenant.dsl()
                .update(r)
                .set(r.CD_COD_TB_01101, code)
                .set(r.DS_DESC_TB_01101, description)
                .set(r.CK_RES_TB_01101, generates)
                .set(r.CK_FOLH_TB_01101, payroll)
                .where(r.PK_ID_TB_01101.eq(id))
                .execute();
    }

    /** the other rules (count hours/days per employee category) follow the system's default */
    public int insertSummary(int code, String description, boolean generates, boolean payroll) {
        var r = HS_TB_01101;
        return tenant.dsl()
                .insertInto(r)
                .set(r.FK_USU_TB_01030, SATURNO_OWNER)
                .set(r.CD_COD_TB_01101, code)
                .set(r.DS_DESC_TB_01101, description)
                .set(r.CK_RES_TB_01101, generates)
                .set(r.CK_FOLH_TB_01101, payroll)
                .set(r.CK_CTHOR_TB_01101, true)
                .set(r.ST_TRHOR_TB_01101, "H")
                .set(r.ST_DVHOR_TB_01101, "M")
                .set(r.CK_CTMEN_TB_01101, true)
                .set(r.ST_TRMEN_TB_01101, "H")
                .set(r.ST_DVMEN_TB_01101, "M")
                .set(r.CK_CTEST_TB_01101, true)
                .set(r.ST_TREST_TB_01101, "H")
                .set(r.ST_DVEST_TB_01101, "M")
                .set(r.CK_CTPROF_TB_01101, false)
                .set(r.ST_TRPROF_TB_01101, "H")
                .set(r.ST_DVPROF_TB_01101, "M")
                .set(r.CK_EXCL_TB_01101, false)
                .set(r.DT_CRIC_TB_01101, currentLocalDateTime())
                .set(r.CK_UTILIZAR_WEB, false)
                .returningResult(r.PK_ID_TB_01101)
                .fetchOne(r.PK_ID_TB_01101);
    }

    public boolean activeSummary(int id) {
        var r = HS_TB_01101;
        return tenant.dsl().fetchExists(r, r.PK_ID_TB_01101.eq(id).and(notDeleted(r.CK_EXCL_TB_01101)));
    }

    /* ---------- delete: used in a parameter or an overtime table? ---------- */
    /** the code of a parameter (not deleted) that uses the event in one of its event columns; null when none */
    public Integer parameterUsing(int id) {
        // as before, the fk_/pk_ columns that exist in the tenant's hs_tb_01120 (information_schema), also one the
        // generated model does not know; the generated columns only when the catalog answers nothing
        List<String> names = parameterColumns();
        if (names.isEmpty()) for (Field<?> f : HS_TB_01120.fields()) names.add(f.getName());
        List<Condition> uses = new ArrayList<>();
        for (String n : names) {
            if (!(n.startsWith("fk_") || n.startsWith("pk_")) || PARAMETER_NON_EVENT_COLUMNS.contains(n)) continue;
            uses.add(field(name(HS_TB_01120.getName(), n))
                    .coerce(SQLDataType.INTEGER)
                    .eq(id));
        }
        if (uses.isEmpty()) return null;
        return tenant.dsl()
                .select(HS_TB_01120.CD_COD_01120)
                .from(HS_TB_01120)
                .where(coalesce(HS_TB_01120.CK_EXCL_01120, inline(false)).isFalse())
                .and(or(uses))
                .limit(1)
                .fetchOne(HS_TB_01120.CD_COD_01120);
    }

    /** the columns of hs_tb_01120 in the tenant schema */
    List<String> parameterColumns() {
        Table<?> c = table(name("information_schema", "columns"));
        Field<String> n = field(name("columns", "column_name"), String.class);
        return new ArrayList<>(tenant.dsl()
                .select(n)
                .from(c)
                .where(field(name("columns", "table_schema"), String.class).eq(currentSchema()))
                .and(field(name("columns", "table_name"), String.class).eq(HS_TB_01120.getName()))
                .orderBy(field(name("columns", "ordinal_position")))
                .fetch(n));
    }

    public boolean overtimeTableUsing(int id) {
        return tenant.dsl().fetchExists(HS_TB_01191, HS_TB_01191.FK_ID_TB_01100.eq(id));
    }

    public void markDeleted(int id) {
        tenant.dsl()
                .update(HS_TB_01100)
                .set(HS_TB_01100.CH_EXCL_01100, true)
                .where(HS_TB_01100.PK_ID_01100.eq(id))
                .execute();
    }

    /* ---------- saving the event ---------- */
    public boolean otherWithCode(int code, int exceptId) {
        return tenant.dsl()
                .fetchExists(
                        HS_TB_01100,
                        HS_TB_01100
                                .CD_COD_01100
                                .eq(code)
                                .and(notDeletedEvent())
                                .and(HS_TB_01100.PK_ID_01100.ne(exceptId)));
    }

    public void update(int id, EventValues v) {
        var e = HS_TB_01100;
        tenant.dsl()
                .update(e)
                .set(e.DS_DESC_01100, v.description())
                .set(e.CD_COD_01100, v.code())
                .set(e.NR_FTO_01100, v.factor())
                .set(e.CH_HOR_DSR_01100, v.hourlyDsr())
                .set(e.CH_MEN_DSR_01100, v.monthlyDsr())
                .set(e.CH_EST_DSR_01100, v.internDsr())
                .set(e.CH_PRF_DSR_01100, v.teacherDsr())
                .set(e.CK_ESPELHO_HABILITA, v.mirror())
                .set(e.DS_ESPELHO_TEXTO, v.mirrorText())
                .set(e.CK_WEB_HABILITA, v.web())
                .set(e.CK_VERBA_MONETARIA, v.monetary())
                .set(e.FL_ATESTADO, v.medicalCertificate())
                .set(e.CK_ATESTADO, v.medicalCertificate())
                .where(e.PK_ID_01100.eq(id))
                .execute();
    }

    public int insert(EventValues v) {
        var e = HS_TB_01100;
        return tenant.dsl()
                .insertInto(e)
                .set(e.FK_ID_01030, SATURNO_OWNER)
                .set(e.DS_DESC_01100, v.description())
                .set(e.CD_COD_01100, v.code())
                .set(e.NR_FTO_01100, v.factor())
                .set(e.CH_HOR_DSR_01100, v.hourlyDsr())
                .set(e.CH_MEN_DSR_01100, v.monthlyDsr())
                .set(e.CH_EST_DSR_01100, v.internDsr())
                .set(e.CH_PRF_DSR_01100, v.teacherDsr())
                .set(e.CK_ESPELHO_HABILITA, v.mirror())
                .set(e.DS_ESPELHO_TEXTO, v.mirrorText())
                .set(e.CK_WEB_HABILITA, v.web())
                .set(e.CK_VERBA_MONETARIA, v.monetary())
                .set(e.FL_ATESTADO, v.medicalCertificate())
                .set(e.CK_ATESTADO, v.medicalCertificate())
                .set(e.CH_EXCL_01100, false)
                .set(e.DT_CRIC_01100, currentLocalDateTime())
                .returningResult(e.PK_ID_01100)
                .fetchOne(e.PK_ID_01100);
    }

    /** replaces the nature of the event (null = none); the sequence is the next one of that nature */
    public void replaceCategory(int id, String category) {
        tenant.dsl()
                .deleteFrom(HS_TB_01340)
                .where(HS_TB_01340.FK_IDEVEN_TB_01100.eq(id))
                .execute();
        if (category == null) return;
        Integer seq = tenant.dsl()
                .select(coalesce(max(HS_TB_01340.CD_SEQE_TB_01340), inline(-1)).plus(1))
                .from(HS_TB_01340)
                .where(HS_TB_01340.ST_TIPO_TB_01340.eq(category))
                .fetchOne(0, Integer.class);
        tenant.dsl()
                .insertInto(HS_TB_01340)
                .set(HS_TB_01340.CD_SEQE_TB_01340, seq)
                .set(HS_TB_01340.FK_IDEVEN_TB_01100, id)
                .set(HS_TB_01340.ST_TIPO_TB_01340, category)
                .execute();
    }

    /**
     * writes the categories of the event (event_kinds, V49: a table beside hs_tb_01100, which is never altered for
     * this): inserts the row or replaces both values
     */
    public void saveKinds(int id, String suggestionKind, String inconsistencyKind) {
        var k = EVENT_KINDS;
        tenant.dsl()
                .insertInto(k)
                .set(k.EVENT_ID, id)
                .set(k.SUGGESTION_KIND, suggestionKind)
                .set(k.INCONSISTENCY_KIND, inconsistencyKind)
                .onConflict(k.EVENT_ID)
                .doUpdate()
                .set(k.SUGGESTION_KIND, suggestionKind)
                .set(k.INCONSISTENCY_KIND, inconsistencyKind)
                .execute();
    }

    public void deleteSummaryLink(int id) {
        tenant.dsl()
                .deleteFrom(HS_TB_01102)
                .where(HS_TB_01102.FK_ID_TB_01100.eq(id))
                .execute();
    }

    /** links the event to the summary/payroll event, as the next of its sequence */
    public void insertSummaryLink(int summaryId, int id) {
        Integer seq = tenant.dsl()
                .select(coalesce(max(HS_TB_01102.CD_SEQ_TB_01102), inline(-1)).plus(1))
                .from(HS_TB_01102)
                .where(HS_TB_01102.FK_ID_TB_01101.eq(summaryId))
                .fetchOne(0, Integer.class);
        tenant.dsl()
                .insertInto(HS_TB_01102)
                .set(HS_TB_01102.FK_ID_TB_01101, summaryId)
                .set(HS_TB_01102.FK_ID_TB_01100, id)
                .set(HS_TB_01102.CD_SEQ_TB_01102, seq)
                .execute();
    }
}

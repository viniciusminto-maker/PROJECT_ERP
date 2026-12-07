package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01102;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01340;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.currentSchema;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.Table;
import org.springframework.stereotype.Repository;

/*
 * The events (hs_tb_01100) the registrations use: the lists of the event fields, the active check and, for the
 * parameter wizard, the copy of an overtime event with a new factor (with its nature hs_tb_01340 and summaries
 * hs_tb_01102). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class RegistrationEventsDAO {
    private final TenantDsl tenant;

    /** an event: factor as stored (null = none); deleted = ch_excl_01100 */
    public record EventRow(Integer id, Integer code, String description, BigDecimal factor, boolean deleted) {}

    /** the events by code (activeOnly = without the deleted ones) */
    public List<EventRow> events(boolean activeOnly) {
        var e = HS_TB_01100;
        Field<Boolean> deleted = coalesce(e.CH_EXCL_01100, inline(false));
        return tenant.dsl()
                .select(e.PK_ID_01100, e.CD_COD_01100, e.DS_DESC_01100, e.NR_FTO_01100, deleted)
                .from(e)
                .where(activeOnly ? deleted.isFalse() : noCondition())
                .orderBy(e.CD_COD_01100)
                .fetch(r ->
                        new EventRow(r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5())));
    }

    public boolean isActive(int id) {
        var e = HS_TB_01100;
        return tenant.dsl()
                .fetchExists(
                        e,
                        e.PK_ID_01100
                                .eq(id)
                                .and(coalesce(e.CH_EXCL_01100, inline(false)).isFalse()));
    }

    public int nextCode() {
        Integer c = tenant.dsl()
                .select(coalesce(max(HS_TB_01100.CD_COD_01100), inline(0)).plus(1))
                .from(HS_TB_01100)
                .fetchOne(0, Integer.class);
        return c == null ? 1 : c;
    }

    /**
     * copies the model event with another description, code and factor (and the creation date now); the new id. As
     * before, every real column of hs_tb_01100 in the tenant schema (information_schema) is copied, also one the
     * generated model does not know; the generated columns only when the catalog answers nothing.
     */
    public int copyEvent(int modelId, String description, int code, BigDecimal factor) {
        var e = HS_TB_01100;
        List<String> names = eventColumns();
        if (names.isEmpty()) for (Field<?> f : e.fields()) names.add(f.getName());
        List<Field<?>> columns = new ArrayList<>();
        List<Field<?>> values = new ArrayList<>();
        for (String c : names) {
            if (c.equals(e.PK_ID_01100.getName())) continue;
            Field<Object> f = field(name(c));
            columns.add(f);
            if (c.equals(e.DS_DESC_01100.getName())) values.add(val(description));
            else if (c.equals(e.CD_COD_01100.getName())) values.add(val(code));
            else if (c.equals(e.NR_FTO_01100.getName())) values.add(val(factor));
            else if (c.equals(e.DT_CRIC_01100.getName())) values.add(currentLocalDateTime());
            else values.add(f);
        }
        return tenant.dsl()
                .insertInto(e, columns)
                .select(tenant.dsl().select(values).from(e).where(e.PK_ID_01100.eq(modelId)))
                .returningResult(e.PK_ID_01100)
                .fetchOne(e.PK_ID_01100);
    }

    /** the columns of hs_tb_01100 in the tenant schema, in their order */
    List<String> eventColumns() {
        Table<?> c = table(name("information_schema", "columns"));
        Field<String> n = field(name("columns", "column_name"), String.class);
        return new ArrayList<>(tenant.dsl()
                .select(n)
                .from(c)
                .where(field(name("columns", "table_schema"), String.class).eq(currentSchema()))
                .and(field(name("columns", "table_name"), String.class).eq(HS_TB_01100.getName()))
                .orderBy(field(name("columns", "ordinal_position")))
                .fetch(n));
    }

    /** gives the new event the natures (positive/overtime...) of the model, each at the end of its type */
    public void copyNatures(int modelId, int newId) {
        var n = HS_TB_01340;
        List<String> types = tenant.dsl()
                .select(n.ST_TIPO_TB_01340)
                .from(n)
                .where(n.FK_IDEVEN_TB_01100.eq(modelId))
                .fetch(n.ST_TIPO_TB_01340);
        for (String type : types) {
            Integer seq = tenant.dsl()
                    .select(coalesce(max(n.CD_SEQE_TB_01340), inline(-1)).plus(1))
                    .from(n)
                    .where(n.ST_TIPO_TB_01340.eq(type))
                    .fetchOne(0, Integer.class);
            tenant.dsl()
                    .insertInto(n)
                    .set(n.CD_SEQE_TB_01340, seq)
                    .set(n.FK_IDEVEN_TB_01100, newId)
                    .set(n.ST_TIPO_TB_01340, type)
                    .execute();
        }
    }

    /** puts the new event in the summaries of the model, each at the end */
    public void copySummaries(int modelId, int newId) {
        var s = HS_TB_01102;
        List<Integer> summaries = tenant.dsl()
                .select(s.FK_ID_TB_01101)
                .from(s)
                .where(s.FK_ID_TB_01100.eq(modelId))
                .fetch(s.FK_ID_TB_01101);
        for (Integer summary : summaries) {
            Integer seq = tenant.dsl()
                    .select(coalesce(max(s.CD_SEQ_TB_01102), inline(0)).plus(1))
                    .from(s)
                    .where(s.FK_ID_TB_01101.eq(summary))
                    .fetchOne(0, Integer.class);
            tenant.dsl()
                    .insertInto(s)
                    .set(s.FK_ID_TB_01101, summary)
                    .set(s.FK_ID_TB_01100, newId)
                    .set(s.CD_SEQ_TB_01102, seq)
                    .execute();
        }
    }
}

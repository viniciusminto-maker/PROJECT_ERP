package com.projecterp.ponto.dao.routines;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01370;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01371;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01372;
import static org.jooq.impl.DSL.asterisk;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.QueryPart;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Routines -> allowance schedules (hs_tb_01370 schedule, hs_tb_01371 dates, hs_tb_01372 employees). Reading is jOOQ on
 * the generated tables; saving, reading one and deleting go through the Saturno functions (retorna_programacao_abono,
 * salva_programacao_abonos, exclui_programacao_abono), called with a minimal jOOQ template "select * from fn(...)" with
 * bound values (the functions are not generated: DDLDatabase does not read plpgsql).
 */
@Repository
@RequiredArgsConstructor
public class AllowanceSchedulesDAO {
    /** first argument of salva_programacao_abonos: the Saturno user (the API always sent 1) */
    private static final int SATURNO_USER = 1;

    private final TenantDsl tenant;

    /** a schedule of the list with its counts */
    public record SummaryRow(
            Integer id,
            Integer code,
            String description,
            String type,
            Integer value,
            String origin,
            String destination,
            String justification,
            int dateCount,
            LocalDate firstDate,
            LocalDate lastDate,
            int employeeCount) {}

    /** one schedule as retorna_programacao_abono returns it */
    public record DetailRow(
            Integer id,
            Integer code,
            String description,
            String acting,
            String type,
            Integer value,
            Integer minimum,
            Integer maximum,
            Integer originEventId,
            Integer destinationEventId,
            Integer justificationId) {}

    /** an employee of a schedule */
    public record EmployeeRow(Integer id, String name, Long badge, Integer companyId) {}

    /** what the save/delete functions answer: "return" (the id, or a flag; 0/false/null = refused) and the message */
    public record FunctionResult(Object returned, String message) {
        public boolean ok() {
            return returned instanceof Boolean b
                    ? b
                    : returned instanceof Number n ? n.doubleValue() != 0 : returned != null && !"".equals(returned);
        }

        /** the id returned by the save function (null when it is not a number) */
        public Integer id() {
            return returned instanceof Number n ? n.intValue() : null;
        }
    }

    /** the values of a schedule to save (id 0 = new) */
    public record Values(
            int id,
            int code,
            String description,
            String acting,
            String type,
            int value,
            int minimum,
            int maximum,
            int originEventId,
            int destinationEventId,
            Integer justificationId,
            String employeesXml,
            String datesXml) {}

    public List<SummaryRow> list() {
        var a = HS_TB_01370;
        var o = HS_TB_01100.as("o");
        var d = HS_TB_01100.as("d");
        var j = HS_TB_01180;
        var x = HS_TB_01371.as("x");
        var y = HS_TB_01372.as("y");
        Field<Integer> dates = field(selectCount().from(x).where(x.FK_ID_TB_01370.eq(a.PK_ID_TB_01370)));
        Field<LocalDateTime> first = field(select(min(x.DT_DATA)).from(x).where(x.FK_ID_TB_01370.eq(a.PK_ID_TB_01370)));
        Field<LocalDateTime> last = field(select(max(x.DT_DATA)).from(x).where(x.FK_ID_TB_01370.eq(a.PK_ID_TB_01370)));
        Field<Integer> employees = field(selectCount().from(y).where(y.FK_ID_TB_01370.eq(a.PK_ID_TB_01370)));
        return tenant.dsl()
                .select(
                        a.PK_ID_TB_01370,
                        a.CD_CODIGO,
                        a.DS_DESCRICAO,
                        a.ST_VALOR_TIPO,
                        a.VL_VALOR_ABONAR,
                        o.CD_COD_01100
                                .cast(SQLDataType.VARCHAR)
                                .concat(inline(" – "))
                                .concat(o.DS_DESC_01100),
                        d.CD_COD_01100
                                .cast(SQLDataType.VARCHAR)
                                .concat(inline(" – "))
                                .concat(d.DS_DESC_01100),
                        j.DS_DESC_01180,
                        dates,
                        first,
                        last,
                        employees)
                .from(a)
                .leftJoin(o)
                .on(o.PK_ID_01100.eq(a.FK_ID_ORIGEM_TB_01100))
                .leftJoin(d)
                .on(d.PK_ID_01100.eq(a.FK_ID_DESTINO_TB_01100))
                .leftJoin(j)
                .on(j.PK_ID_HS_TB_01180.eq(a.FK_ID_JUSTIFIC_TB_01180))
                .orderBy(a.CD_CODIGO)
                .fetch(r -> new SummaryRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9() == null ? 0 : r.value9(),
                        r.value10() == null ? null : r.value10().toLocalDate(),
                        r.value11() == null ? null : r.value11().toLocalDate(),
                        r.value12() == null ? 0 : r.value12()));
    }

    /** one schedule (retorna_programacao_abono(id, 0)); null when it does not exist */
    public DetailRow find(int id) {
        Record r = function("retorna_programacao_abono", val(id), inline(0));
        if (r == null) return null;
        return new DetailRow(
                integer(r, "id"),
                integer(r, "codigo"),
                r.get("descricao", String.class),
                r.get("atuacao", String.class),
                r.get("valor_tipo", String.class),
                integer(r, "abono_valor"),
                integer(r, "abono_minimo"),
                integer(r, "abono_maximo"),
                integer(r, "origem_id"),
                integer(r, "destino_id"),
                integer(r, "justificativa_id"));
    }

    /** the dates of the schedule, in order */
    public List<LocalDate> dates(int id) {
        return tenant.dsl()
                .select(HS_TB_01371.DT_DATA)
                .from(HS_TB_01371)
                .where(HS_TB_01371.FK_ID_TB_01370.eq(id))
                .orderBy(HS_TB_01371.DT_DATA)
                .fetch(r -> r.value1().toLocalDate());
    }

    /** the employees of the schedule, by name */
    public List<EmployeeRow> employees(int id) {
        var x = HS_TB_01372;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, p.FK_EMPR_HS_TB_01170)
                .from(x)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(x.FK_ID_TB_01170))
                .where(x.FK_ID_TB_01370.eq(id))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new EmployeeRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the employee ids of the schedule (no order) */
    public List<Integer> employeeIds(int id) {
        return tenant.dsl()
                .select(HS_TB_01372.FK_ID_TB_01170)
                .from(HS_TB_01372)
                .where(HS_TB_01372.FK_ID_TB_01370.eq(id))
                .fetch(HS_TB_01372.FK_ID_TB_01170);
    }

    /** how many of the employees exist inside the caller's companies (null = all) */
    public int countInScope(Collection<Integer> employeeIds, Collection<Integer> scope) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .fetchCount(p, p.PK_ID_HS_TB_01170.in(employeeIds).and(PersonConditions.companyScope(p, scope)));
    }

    public FunctionResult save(Values v) {
        Record r = function(
                "salva_programacao_abonos",
                inline(SATURNO_USER),
                val(v.id()),
                val(v.code()),
                val(v.description()),
                val(v.acting()),
                val(v.type()),
                val(v.value()),
                val(v.minimum()),
                val(v.maximum()),
                val(v.originEventId()),
                val(v.destinationEventId()),
                val(v.justificationId(), SQLDataType.INTEGER),
                val(v.employeesXml()).cast(SQLDataType.XML),
                val(v.datesXml()).cast(SQLDataType.XML));
        return result(r);
    }

    public FunctionResult delete(int id) {
        return result(function("exclui_programacao_abono", val(id)));
    }

    /* ------------------------------------------------------------------ helpers */

    private Record function(String fn, Field<?>... args) {
        return tenant.dsl()
                .select(asterisk())
                .from(DSL.table("{0}({1})", name(fn), DSL.list(List.<QueryPart>of(args))))
                .fetchOne();
    }

    private static FunctionResult result(Record r) {
        if (r == null) return new FunctionResult(null, null);
        return new FunctionResult(r.get("return"), r.get("message", String.class));
    }

    private static Integer integer(Record r, String column) {
        Object v = r.get(column);
        return v instanceof Number n ? Integer.valueOf(n.intValue()) : null;
    }
}

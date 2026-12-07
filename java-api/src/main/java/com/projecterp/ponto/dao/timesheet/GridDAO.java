package com.projecterp.ponto.dao.timesheet;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01210;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01320;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01321;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01322;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01323;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01381;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01382;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01383;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.LOC_BATIDAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.stringAggDistinct;
import static org.jooq.impl.DSL.sum;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.enums.PunchType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

/*
 * The data of the timesheet grid (GridService) and of the employee header: day control rows and punches (hs_tb_01310),
 * calculated events (hs_tb_01320), allowances (hs_tb_01321), postings (hs_tb_01322), the hour bank closing (hs_tb_01323),
 * schedules (hs_tb_01140), parameters (hs_tb_01120), the columns of the parameter (hs_tb_01381/2/3) and the GPS of the
 * app punches (loc_batidas_api). A period [start, end] covers the whole days: start 00:00 <= t < end + 1 day 00:00.
 */
@Repository
@RequiredArgsConstructor
public class GridDAO {
    /** the punch rows the grid shows (valid ones, missing and disregarded) */
    private static final List<String> GRID_PUNCH_TYPES = List.of(
            PunchType.ORIGINAL.value(),
            PunchType.INCLUDED.value(),
            PunchType.MISSING.value(),
            PunchType.DISREGARDED.value(),
            PunchType.ROLLOVER_Y.value(),
            PunchType.ROLLOVER_P.value(),
            PunchType.ROLLOVER_NEXT.value(),
            PunchType.ROLLOVER_PREVIOUS.value());

    /** hour bank closing row type of hs_tb_01323 */
    public static final String BANK_CLOSING = "B";

    private final TenantDsl tenant;

    /** the employee with his schedule code, parameter and company period */
    public record EmployeeRow(
            Integer id,
            String name,
            Long badge,
            String payrollCode,
            LocalDateTime admission,
            Integer parameterId,
            Integer scheduleCode,
            Integer companyId,
            String company,
            LocalDateTime periodStart,
            LocalDateTime periodEnd,
            boolean dismissed) {}

    /** a day control row (type X): activity, schedule code and parameter of the day */
    public record DayControlRow(LocalDate day, Integer activity, Integer schedule, Integer parameter) {}

    /** a punch row: id, day it belongs to, date-time, type, clock series, justification */
    public record PunchRow(
            long id, LocalDate day, LocalDateTime dateTime, String type, String series, String justification) {}

    /** events of a day summed: event id, total minutes, code and description */
    public record EventRow(LocalDate day, Integer event, long total, Integer code, String description) {}

    /** allowance of a day: total minutes and the reasons */
    public record AllowanceRow(LocalDate day, long total, String reason) {}

    /** a column of the parameter: sequence, title and one of its events (null when the column has none) */
    public record ColumnEventRow(Integer sequence, String title, Integer event) {}

    /** a parameter: id, code and the absence event */
    public record ParameterRow(Integer id, Integer code, Integer absenceEvent) {}

    /** GPS of an app punch: minute "yyyy-mm-dd HH:mm", latitude, longitude, accuracy */
    public record LocationRow(LocalDateTime dateTime, Double lat, Double lng, Float accuracy) {}

    /** schedule of a weekday (0 = Sunday): entry, meal exit and exit minutes */
    public record WeekdaySchedule(Integer entry, Integer mealExit, Integer exit) {}

    /** a schedule by code with its seven weekdays */
    public record ScheduleRow(Integer code, List<WeekdaySchedule> weekdays) {}

    public EmployeeRow employee(int employeeId) {
        var p = HS_TB_01170;
        var h = HS_TB_01140;
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.DT_ADMS_HS_TB_01170,
                        p.FK_PRD_HS_TB_01120,
                        h.CD_CODIGO,
                        e.PK_ID_TB_01050,
                        e.DS_RZ_TB_01050,
                        e.DT_FCH_INI_TB_01050,
                        e.DT_FCH_FIM_TB_0105,
                        coalesce(p.CK_DESL_01170, inline(false)))
                .from(p)
                .leftJoin(h)
                .on(h.PK_ID_01140.eq(p.FK_HOR_HS_TB_01140))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(r -> new EmployeeRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10(),
                        r.value11(),
                        Boolean.TRUE.equals(r.value12())));
    }

    public List<DayControlRow> dayControls(int employeeId, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.DT_DATA_01310, t.CD_ATV_01310, t.CD_HOR_01310, t.ID_PARAMETRO_DIA)
                .from(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.eq(PunchType.DAY_CONTROL.value()))
                .and(t.CK_EXCL_01310.isFalse())
                .and(in(t.DT_DATA_01310, start, end))
                .fetch(r -> new DayControlRow(r.value1().toLocalDate(), r.value2(), r.value3(), r.value4()));
    }

    public List<PunchRow> punches(int employeeId, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        var j = HS_TB_01210;
        Field<String> justification =
                field(select(j.DS_DESC_TB_01210).from(j).where(j.PK_ID_TB_01210.eq(t.FK_JUST_01310)));
        return tenant.dsl()
                .select(t.PK_ID_01310, t.DT_DATA_01310, t.DT_DTM_01310, t.ST_TIP_01310, t.NM_SER_01310, justification)
                .from(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.in(GRID_PUNCH_TYPES))
                .and(t.CK_EXCL_01310.isFalse())
                .and(in(t.DT_DATA_01310, start, end))
                .orderBy(t.DT_DTM_01310)
                .fetch(r -> new PunchRow(
                        r.value1(), r.value2().toLocalDate(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    /** calculated events (hs_tb_01320) summed by day and event */
    public List<EventRow> events(int employeeId, LocalDate start, LocalDate end) {
        var a = HS_TB_01320;
        var e = HS_TB_01100;
        Field<LocalDate> day = a.DT_MARC_TB_01320.cast(LocalDate.class);
        Field<BigDecimal> total = sum(a.CD_TOTAL_TB_01320);
        return tenant.dsl()
                .select(day, a.FK_EVENTO_TB_01320, total, e.CD_COD_01100, e.DS_DESC_01100)
                .from(a)
                .join(e)
                .on(e.PK_ID_01100.eq(a.FK_EVENTO_TB_01320))
                .where(a.FK_FUNC_TB_01320.eq(employeeId))
                .and(in(a.DT_MARC_TB_01320, start, end))
                .groupBy(day, a.FK_EVENTO_TB_01320, e.CD_COD_01100, e.DS_DESC_01100)
                .fetch(r -> new EventRow(r.value1(), r.value2(), longOf(r.value3()), r.value4(), r.value5()));
    }

    /** allowances (hs_tb_01321) of each day: total and the distinct reasons */
    public List<AllowanceRow> allowances(int employeeId, LocalDate start, LocalDate end) {
        var a = HS_TB_01321;
        var j = HS_TB_01180;
        Field<LocalDate> day = a.DT_MARC_TB_01321.cast(LocalDate.class);
        return tenant.dsl()
                .select(
                        day,
                        sum(a.CD_TOTAL_TB_01321),
                        stringAggDistinct(j.DS_DESC_01180, ", ").orderBy(j.DS_DESC_01180))
                .from(a)
                .leftJoin(j)
                .on(j.PK_ID_HS_TB_01180.eq(a.FK_MOTV_TB_01180))
                .where(a.FK_FUNC_TB_01321.eq(employeeId))
                .and(in(a.DT_MARC_TB_01321, start, end))
                .groupBy(day)
                .fetch(r -> new AllowanceRow(r.value1(), longOf(r.value2()), r.value3()));
    }

    /** events of the allowances (hs_tb_01321.fk_evt_p) with a positive total */
    public List<EventRow> allowanceEvents(int employeeId, LocalDate start, LocalDate end) {
        var a = HS_TB_01321;
        var e = HS_TB_01100;
        Field<LocalDate> day = a.DT_MARC_TB_01321.cast(LocalDate.class);
        Field<BigDecimal> total = sum(a.CD_TOTAL_TB_01321);
        return tenant.dsl()
                .select(day, a.FK_EVT_P_TB_01321, total, e.CD_COD_01100, e.DS_DESC_01100)
                .from(a)
                .join(e)
                .on(e.PK_ID_01100.eq(a.FK_EVT_P_TB_01321))
                .where(a.FK_FUNC_TB_01321.eq(employeeId))
                .and(in(a.DT_MARC_TB_01321, start, end))
                .groupBy(day, a.FK_EVT_P_TB_01321, e.CD_COD_01100, e.DS_DESC_01100)
                .having(total.gt(BigDecimal.ZERO))
                .fetch(r -> new EventRow(r.value1(), r.value2(), longOf(r.value3()), r.value4(), r.value5()));
    }

    /** postings (hs_tb_01322) with a positive total */
    public List<EventRow> postings(int employeeId, LocalDate start, LocalDate end) {
        var l = HS_TB_01322;
        var e = HS_TB_01100;
        Field<LocalDate> day = l.DT_DATA_TB_01322.cast(LocalDate.class);
        Field<BigDecimal> total = sum(l.CD_TOTL_TB_01322);
        return tenant.dsl()
                .select(day, l.FK_EVET_TB_01322, total, e.CD_COD_01100, e.DS_DESC_01100)
                .from(l)
                .join(e)
                .on(e.PK_ID_01100.eq(l.FK_EVET_TB_01322))
                .where(l.FK_FUNC_TB_01322.eq(employeeId))
                .and(in(l.DT_DATA_TB_01322, start, end))
                .groupBy(day, l.FK_EVET_TB_01322, e.CD_COD_01100, e.DS_DESC_01100)
                .having(total.gt(BigDecimal.ZERO))
                .fetch(r -> new EventRow(r.value1(), r.value2(), longOf(r.value3()), r.value4(), r.value5()));
    }

    /** schedules not deleted, with entry/meal exit/exit of each weekday (Sunday first) */
    public List<ScheduleRow> schedules() {
        var h = HS_TB_01140;
        List<List<TableField<Record, Integer>>> days = List.of(
                List.of(h.CD_DOM_ENTRADA, h.CD_DOM_SAIDAREFEICAO, h.CD_DOM_SAIDA),
                List.of(h.CD_SEG_ENTRADA, h.CD_SEG_SAIDAREFEICAO, h.CD_SEG_SAIDA),
                List.of(h.CD_TER_ENTRADA, h.CD_TER_SAIDAREFEICAO, h.CD_TER_SAIDA),
                List.of(h.CD_QUA_ENTRADA, h.CD_QUA_SAIDAREFEICAO, h.CD_QUA_SAIDA),
                List.of(h.CD_QUI_ENTRADA, h.CD_QUI_SAIDAREFEICAO, h.CD_QUI_SAIDA),
                List.of(h.CD_SEX_ENTRADA, h.CD_SEX_SAIDAREFEICAO, h.CD_SEX_SAIDA),
                List.of(h.CD_SAB_ENTRADA, h.CD_SAB_SAIDAREFEICAO, h.CD_SAB_SAIDA));
        List<Field<?>> fields = new java.util.ArrayList<>();
        fields.add(h.CD_CODIGO);
        days.forEach(fields::addAll);
        return tenant.dsl()
                .select(fields)
                .from(h)
                .where(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                .fetch(r -> new ScheduleRow(
                        r.get(h.CD_CODIGO),
                        days.stream()
                                .map(d -> new WeekdaySchedule(r.get(d.get(0)), r.get(d.get(1)), r.get(d.get(2))))
                                .toList()));
    }

    public List<ParameterRow> parameters() {
        var p = HS_TB_01120;
        return tenant.dsl()
                .select(p.PK_ID_01120, p.CD_COD_01120, p.FK_HF_01120)
                .from(p)
                .fetch(r -> new ParameterRow(r.value1(), r.value2(), r.value3()));
    }

    /** the columns of the employee's parameter and their events, by column sequence */
    public List<ColumnEventRow> columnEvents(Integer parameterId) {
        var cp = HS_TB_01383;
        var c = HS_TB_01381;
        var ev = HS_TB_01382;
        return tenant.dsl()
                .select(c.CD_SEQUENCIA, c.DS_DESCRICAO, ev.FK_ID_EVENTO)
                .from(cp)
                .join(c)
                .on(c.FK_ID_TB_01380.eq(cp.FK_ID_TB_01380))
                .leftJoin(ev)
                .on(ev.FK_ID_TB_01380.eq(c.FK_ID_TB_01380).and(ev.CD_SEQUENCIA_TB_01381.eq(c.CD_SEQUENCIA)))
                .where(cp.FK_PARAMETROS.eq(parameterId))
                .orderBy(c.CD_SEQUENCIA, ev.CD_SEQUENCIA)
                .fetch(r -> new ColumnEventRow(r.value1(), r.value2(), r.value3()));
    }

    /** GPS of the app punches from the day before start to the day after end */
    public List<LocationRow> locations(int employeeId, LocalDate start, LocalDate end) {
        var l = LOC_BATIDAS_API;
        return tenant.dsl()
                .select(l.DT_MARC, l.NM_LAT, l.NM_LNG, l.NM_PRECISAO)
                .from(l)
                .where(l.FK_PESSOA.eq(employeeId))
                .and(l.DT_MARC.ge(start.minusDays(1).atStartOfDay()))
                .and(l.DT_MARC.lt(end.plusDays(2).atStartOfDay()))
                .fetch(r -> new LocationRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the hour bank of the month of the date is already closed for the employee? */
    public boolean bankAlreadyClosed(int employeeId, LocalDate date) {
        var b = HS_TB_01323;
        return tenant.dsl()
                .fetchExists(
                        b,
                        b.FK_ID_TB_01170
                                .eq(employeeId)
                                .and(b.ST_TIP_TB_01323.eq(BANK_CLOSING))
                                .and(b.CD_MES_TB_01323.eq(date.getMonthValue()))
                                .and(b.CD_ANO_TB_01323.eq(date.getYear())));
    }

    /** start 00:00 <= t < end + 1 day 00:00 */
    private static org.jooq.Condition in(Field<LocalDateTime> f, LocalDate start, LocalDate end) {
        return f.ge(start.atStartOfDay()).and(f.lt(end.plusDays(1).atStartOfDay()));
    }

    private static long longOf(BigDecimal v) {
        return v == null ? 0 : v.longValue();
    }
}

package com.projecterp.ponto.dao.timesheet;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EVENT_KINDS;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01210;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01315;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01320;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_02010;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_02011;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sum;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.timesheet.OptionDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetEmployeeDTO;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.enums.TimesheetDayField;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.QueryPart;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * The timesheet maintenance data (Timesheet screen): punches (hs_tb_01310), the day table (hs_tb_01315), on-call
 * periods (hs_tb_02010/02011), the option lists and the Saturno procedures of the timesheet (calculo_002 allowance,
 * calculo_005 punch, calculo_011 manual posting, calculo_012 schedule change). jOOQ only; the transaction is the
 * service's. The procedures are called with named arguments (the routine signatures are the Saturno's) and with the
 * values as untyped literals, as before, so PostgreSQL picks the parameter type; they are the only templates here.
 */
@Repository
@RequiredArgsConstructor
public class TimesheetDAO {
    /** Saturno user passed to the procedures (the API has no row in the Saturno user table; see ADR-004) */
    private static final int ENGINE_USER = 1;

    /** series written on the punches included by the API */
    public static final String SERIES_WEB = "WEB";

    public static final String SERIES_SUGGESTION = "SUGESTAO";
    public static final String SERIES_SIMULATION = "SIMULACAO";

    /** savepoint of one simulation of the suggestions */
    private static final String SIMULATION_SAVEPOINT = "sim";

    private static final List<String> INCLUDED_TYPES =
            List.of(PunchType.INCLUDED.value(), PunchType.ROLLOVER_NEXT.value(), PunchType.ROLLOVER_PREVIOUS.value());

    private final TenantDsl tenant;

    /* ------------------------------------------------------------------ rows */

    /** the day control row values: activity, schedule code, parameter */
    public record DayControl(Integer activity, Integer schedule, Integer parameter) {}

    /** a punch: employee, stored type, day it belongs to, date-time */
    public record PunchInfo(long id, Integer employeeId, String type, LocalDate day, LocalDateTime dateTime) {}

    /** an on-call period */
    public record StandbyPeriod(Integer id, LocalDateTime start, LocalDateTime end) {}

    /** the days covered by on-call periods of the employee and how many were found */
    public record StandbyRange(LocalDate start, LocalDate end, int count) {}

    /** total minutes of an event description on a day (simulation), with its stored suggestion_kind (event_kinds; null = not classified) */
    public record EventTotal(String description, String suggestionKind, long minutes) {}

    /** a valid punch with the day it belongs to (history of the suggestions) */
    public record DayPunch(LocalDate day, LocalDateTime dateTime) {}

    /** the planned times of one weekday of a schedule: entry, meal exit, meal return and exit, each with its day */
    public record PlannedTime(Integer minutes, Integer reference) {}

    /** a schedule with its planned times by weekday ("dom".."sab") */
    public record SchedulePlan(Integer code, Map<String, List<PlannedTime>> byWeekday) {}

    /* ------------------------------------------------------------------ including punches */

    public boolean punchReasonExists(int reasonId) {
        return tenant.dsl().fetchExists(HS_TB_01210, HS_TB_01210.PK_ID_TB_01210.eq(reasonId));
    }

    /** the day control row (type X) of the employee on the day, or null */
    public Long controlRowId(int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.PK_ID_01310)
                .from(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.eq(PunchType.DAY_CONTROL.value()))
                .and(t.CK_EXCL_01310.isFalse())
                .and(onDay(t.DT_DATA_01310, day))
                .limit(1)
                .fetchOne(t.PK_ID_01310);
    }

    /** opens the day: control row at 23:59:59 with activity 1 (normal day), the schedule and the parameter */
    public Long insertControl(int employeeId, LocalDate day, Integer scheduleCode, Integer parameterId) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .insertInto(t)
                .set(t.FK_FUNC_01170, employeeId)
                .set(t.DT_DATA_01310, day.atTime(23, 59, 59))
                .set(t.CD_DSM_01310, weekday(day))
                .set(t.ST_TIP_01310, PunchType.DAY_CONTROL.value())
                .set(t.CD_ATV_01310, 1)
                .set(t.CD_HOR_01310, scheduleCode)
                .set(t.ID_PARAMETRO_DIA, parameterId)
                .set(t.CK_EXCL_01310, false)
                .set(t.DT_CRIACAO, currentLocalDateTime())
                .returningResult(t.PK_ID_01310)
                .fetchOne(t.PK_ID_01310);
    }

    /** activity, schedule and parameter of the day control row (null when the day was not opened) */
    public DayControl controlDay(int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.CD_ATV_01310, t.CD_HOR_01310, t.ID_PARAMETRO_DIA)
                .from(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.eq(PunchType.DAY_CONTROL.value()))
                .and(onDay(t.DT_DATA_01310, day))
                .limit(1)
                .fetchOne(r -> new DayControl(r.value1(), r.value2(), r.value3()));
    }

    /** a valid punch already at this date-time */
    public boolean punchExists(int employeeId, LocalDateTime dateTime) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .fetchExists(
                        t,
                        t.FK_FUNC_01170
                                .eq(employeeId)
                                .and(t.ST_TIP_01310.in(PunchType.validCodes()))
                                .and(t.CK_EXCL_01310.isFalse())
                                .and(t.DT_DTM_01310.eq(dateTime)));
    }

    /** calculo_005 including a punch (minutes from 00:00 of the day; type I, > or <) */
    public void callIncludePunch(
            int employeeId, LocalDate day, int minutes, String type, Integer schedule, Integer activity) {
        call(
                "calculo_005",
                List.of(
                        "p_id_funcionario",
                        "p_id_usuario",
                        "p_data_atuacao",
                        "p_marcacao",
                        "p_tipo",
                        "p_codigo_horario",
                        "p_atividade",
                        "p_id_marcacao"),
                arg(employeeId),
                arg(ENGINE_USER),
                timestamp(day.atStartOfDay()),
                arg(minutes),
                inline(type),
                arg(schedule),
                arg(activity),
                arg(0));
    }

    /** calculo_005 changing a punch: D disregards, E deletes an included one */
    public void callChangePunch(
            int employeeId, LocalDateTime dateTime, String type, Integer schedule, Integer activity, long punchId) {
        call(
                "calculo_005",
                List.of(
                        "p_id_funcionario",
                        "p_id_usuario",
                        "p_data_atuacao",
                        "p_marcacao",
                        "p_tipo",
                        "p_codigo_horario",
                        "p_atividade",
                        "p_id_marcacao"),
                arg(employeeId),
                arg(ENGINE_USER),
                timestamp(dateTime),
                inline((String) null),
                inline(type),
                arg(schedule),
                arg(activity),
                arg(punchId));
    }

    /** the reason of the included punch the original routine has just written (it does not take the reason) */
    public void setIncludedPunchReason(int employeeId, LocalDateTime dateTime, int reasonId) {
        var t = HS_TB_01310;
        tenant.dsl()
                .update(t)
                .set(t.FK_JUST_01310, reasonId)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.in(INCLUDED_TYPES))
                .and(t.CK_EXCL_01310.isFalse())
                .and(t.DT_DTM_01310.eq(dateTime))
                .and(t.FK_JUST_01310.isNull())
                .execute();
    }

    /** an included punch (type I) written directly (base without calculo_005) */
    public void insertPunch(
            int employeeId, LocalDate day, LocalDateTime dateTime, DayControl ctl, Integer reasonId, String series) {
        var t = HS_TB_01310;
        tenant.dsl()
                .insertInto(t)
                .set(t.FK_FUNC_01170, employeeId)
                .set(t.DT_DATA_01310, day.atStartOfDay())
                .set(t.DT_DTM_01310, dateTime)
                .set(t.CD_DSM_01310, weekday(day))
                .set(t.ST_TIP_01310, PunchType.INCLUDED.value())
                .set(t.CD_ATV_01310, activityOf(ctl))
                .set(t.CD_HOR_01310, ctl == null ? null : ctl.schedule())
                .set(t.ID_PARAMETRO_DIA, ctl == null ? null : ctl.parameter())
                .set(t.FK_JUST_01310, reasonId)
                .set(t.NM_SER_01310, series)
                .set(t.CK_EXCL_01310, false)
                .set(t.DT_CRIACAO, currentLocalDateTime())
                .execute();
    }

    /** the missing-punch marks (F) of the day */
    public void deleteMissingMarks(int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        tenant.dsl()
                .deleteFrom(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.eq(PunchType.MISSING.value()))
                .and(onDay(t.DT_DATA_01310, day))
                .execute();
    }

    /* ------------------------------------------------------------------ employees and the grid import */

    /** employees of the screen list: not deleted, dismissed only when asked, company, name/badge, caller's scope */
    public List<TimesheetEmployeeDTO> employees(
            boolean dismissed, Integer companyId, String search, Collection<Integer> companies) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        Condition c =
                coalesce(p.CK_EXCL_01170, inline(false)).isFalse().and(PersonConditions.companyScope(p, companies));
        if (!dismissed) c = c.and(coalesce(p.CK_DESL_01170, inline(false)).isFalse());
        if (companyId != null) c = c.and(p.FK_EMPR_HS_TB_01170.eq(companyId));
        if (!search.isEmpty())
            c = c.and(p.DS_NOME_HS_TB_01170
                    .containsIgnoreCase(search)
                    .or(p.NM_CODCH_HS_TB_01170.cast(String.class).eq(search)));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        e.DS_RZ_TB_01050,
                        coalesce(p.CK_DESL_01170, inline(false)))
                .from(p)
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(c)
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new TimesheetEmployeeDTO(
                        r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5())));
    }

    /** how many punch rows the employee has around the period (day before start to day after end) */
    public int punchCountAround(int employeeId, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .fetchCount(
                        t,
                        t.FK_FUNC_01170
                                .eq(employeeId)
                                .and(t.DT_DTM_01310.ge(start.minusDays(1).atStartOfDay()))
                                .and(t.DT_DTM_01310.lt(end.plusDays(2).atStartOfDay())));
    }

    /* ------------------------------------------------------------------ disregard / restore / delete */

    public PunchInfo punch(long punchId) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.PK_ID_01310, t.FK_FUNC_01170, t.ST_TIP_01310, t.DT_DATA_01310, t.DT_DTM_01310)
                .from(t)
                .where(t.PK_ID_01310.eq(punchId))
                .fetchOne(r -> new PunchInfo(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4() == null ? null : r.value4().toLocalDate(),
                        r.value5()));
    }

    /** a punch of the employee on the day (approving the suggestions) */
    public PunchInfo punchOfDay(long punchId, int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.PK_ID_01310, t.FK_FUNC_01170, t.ST_TIP_01310, t.DT_DATA_01310, t.DT_DTM_01310)
                .from(t)
                .where(t.PK_ID_01310.eq(punchId))
                .and(t.FK_FUNC_01170.eq(employeeId))
                .and(onDay(t.DT_DATA_01310, day))
                .fetchOne(r -> new PunchInfo(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4() == null ? null : r.value4().toLocalDate(),
                        r.value5()));
    }

    /** schedule and activity stored on the punch row itself */
    public DayControl punchSchedule(long punchId) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.CD_ATV_01310, t.CD_HOR_01310)
                .from(t)
                .where(t.PK_ID_01310.eq(punchId))
                .fetchOne(r -> new DayControl(r.value1(), r.value2(), null));
    }

    /** D disregards an original punch, O restores it */
    public void setPunchType(long punchId, PunchType type) {
        tenant.dsl()
                .update(HS_TB_01310)
                .set(HS_TB_01310.ST_TIP_01310, type.value())
                .where(HS_TB_01310.PK_ID_01310.eq(punchId))
                .execute();
    }

    /** the reason of a correction kept on the punch */
    public void setPunchReason(long punchId, int reasonId) {
        tenant.dsl()
                .update(HS_TB_01310)
                .set(HS_TB_01310.FK_JUST_01310, reasonId)
                .where(HS_TB_01310.PK_ID_01310.eq(punchId))
                .execute();
    }

    public void deletePunch(long punchId) {
        tenant.dsl()
                .deleteFrom(HS_TB_01310)
                .where(HS_TB_01310.PK_ID_01310.eq(punchId))
                .execute();
    }

    /** the employee's name (null when he does not exist) */
    public String employeeName(int employeeId) {
        return tenant.dsl()
                .select(HS_TB_01170.DS_NOME_HS_TB_01170)
                .from(HS_TB_01170)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(HS_TB_01170.DS_NOME_HS_TB_01170);
    }

    /* ------------------------------------------------------------------ batch changes */

    public boolean scheduleExists(int code) {
        return schedulePkByCode(code) != null;
    }

    public boolean parameterExists(int id) {
        return tenant.dsl()
                .fetchExists(
                        HS_TB_01120,
                        HS_TB_01120
                                .PK_ID_01120
                                .eq(id)
                                .and(coalesce(HS_TB_01120.CK_EXCL_01120, inline(false))
                                        .isFalse()));
    }

    /** the id of the schedule (not deleted) with the code; null when none */
    public Integer schedulePkByCode(int code) {
        var h = HS_TB_01140;
        return tenant.dsl()
                .select(h.PK_ID_01140)
                .from(h)
                .where(h.CD_CODIGO.eq(code))
                .and(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                .limit(1)
                .fetchOne(h.PK_ID_01140);
    }

    /** writes the activity or the schedule id on the day table (hs_tb_01315), inserting the day when missing */
    public void saveDay(TimesheetDayField field, int employeeId, LocalDate day, Integer value) {
        var d = HS_TB_01315;
        TableField<Record, Integer> column = field == TimesheetDayField.ACTIVITY ? d.CD_ATIVIDADE : d.FK_01140;
        int updated = tenant.dsl()
                .update(d)
                .set(column, value)
                .where(d.FK_01170.eq(employeeId))
                .and(onDay(d.DT_DATA, day))
                .execute();
        if (updated == 0)
            tenant.dsl()
                    .insertInto(d)
                    .set(d.FK_01170, employeeId)
                    .set(d.DT_DATA, day.atStartOfDay())
                    .set(column, value)
                    .execute();
    }

    /** calculo_012 changing the schedule of a day */
    public void callChangeSchedule(int employeeId, LocalDate day, Integer schedulePk) {
        call(
                "calculo_012",
                List.of("p_id_usuario", "p_id_funcionario", "p_data", "p_id_horario_escala", "p_tipo"),
                arg(ENGINE_USER),
                arg(employeeId),
                timestamp(day.atStartOfDay()),
                arg(schedulePk),
                inline("H"));
    }

    /** writes the activity, schedule code or parameter on every punch row of the day */
    public void updateDayPunches(TimesheetDayField field, int value, int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        TableField<Record, Integer> column =
                switch (field) {
                    case ACTIVITY -> t.CD_ATV_01310;
                    case SCHEDULE -> t.CD_HOR_01310;
                    case PARAMETER -> t.ID_PARAMETRO_DIA;
                };
        tenant.dsl()
                .update(t)
                .set(column, value)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.CK_EXCL_01310.isFalse())
                .and(onDay(t.DT_DATA_01310, day))
                .execute();
    }

    /* ------------------------------------------------------------------ allowance and manual posting */

    /** calculo_002: allowance of the day (value in minutes; type T whole day, P partial) */
    public void callAllowance(
            int employeeId, LocalDate day, int sourceEvent, int targetEvent, int reasonId, int minutes, String type) {
        call(
                "calculo_002",
                List.of(
                        "p_id_usuario",
                        "p_id_funcionario",
                        "p_data_inicio",
                        "p_data_final",
                        "p_id_event_origem",
                        "p_id_event_destino",
                        "p_id_justficatica",
                        "p_valor",
                        "p_criterio",
                        "p_tipo"),
                arg(ENGINE_USER),
                arg(employeeId),
                timestamp(day.atStartOfDay()),
                timestamp(day.atStartOfDay()),
                arg(sourceEvent),
                arg(targetEvent),
                arg(reasonId),
                arg(minutes),
                arg(0),
                inline(type));
    }

    public boolean eventExists(int eventId) {
        return tenant.dsl()
                .fetchExists(
                        HS_TB_01100,
                        HS_TB_01100
                                .PK_ID_01100
                                .eq(eventId)
                                .and(coalesce(HS_TB_01100.CH_EXCL_01100, inline(false))
                                        .isFalse()));
    }

    /** calculo_011: manual posting of an event on the day (minutes) */
    public void callManualPosting(int employeeId, int eventId, int minutes, LocalDate day) {
        call(
                "calculo_011",
                List.of("p_id_usuario", "p_id_funcionario", "p_id_evento", "p_valor", "p_data"),
                arg(ENGINE_USER),
                arg(employeeId),
                arg(eventId),
                arg(minutes),
                timestamp(day.atStartOfDay()));
    }

    /* ------------------------------------------------------------------ on call */

    /** on-call periods of the employee that touch the period, by start */
    public List<StandbyPeriod> standbyPeriods(int employeeId, LocalDate start, LocalDate end) {
        var a = HS_TB_02010;
        var b = HS_TB_02011;
        return tenant.dsl()
                .select(a.PK_ID_02010, a.DT_INICIAL, a.DT_FINAL)
                .from(a)
                .join(b)
                .on(b.FK_ID_02010.eq(a.PK_ID_02010).and(b.FK_ID_01170.eq(employeeId)))
                .where(a.DT_FINAL.ge(start.atStartOfDay()))
                .and(a.DT_INICIAL.lt(end.plusDays(1).atStartOfDay()))
                .orderBy(a.DT_INICIAL)
                .fetch(r -> new StandbyPeriod(r.value1(), r.value2(), r.value3()));
    }

    /** an on-call period of the employee that overlaps [start, end); null when none */
    public StandbyPeriod standbyOverlap(int employeeId, LocalDateTime start, LocalDateTime end) {
        var a = HS_TB_02010;
        var b = HS_TB_02011;
        return tenant.dsl()
                .select(a.PK_ID_02010, a.DT_INICIAL, a.DT_FINAL)
                .from(a)
                .join(b)
                .on(b.FK_ID_02010.eq(a.PK_ID_02010).and(b.FK_ID_01170.eq(employeeId)))
                .where(a.DT_INICIAL.lt(end))
                .and(a.DT_FINAL.gt(start))
                .limit(1)
                .fetchOne(r -> new StandbyPeriod(r.value1(), r.value2(), r.value3()));
    }

    public Integer insertStandby(LocalDateTime start, LocalDateTime end) {
        var a = HS_TB_02010;
        return tenant.dsl()
                .insertInto(a)
                .set(a.DT_INICIAL, start)
                .set(a.DT_FINAL, end)
                .returningResult(a.PK_ID_02010)
                .fetchOne(a.PK_ID_02010);
    }

    public void insertStandbyEmployee(int standbyId, int employeeId) {
        tenant.dsl()
                .insertInto(HS_TB_02011)
                .set(HS_TB_02011.FK_ID_02010, standbyId)
                .set(HS_TB_02011.FK_ID_01170, employeeId)
                .execute();
    }

    /** first and last day of the employee's on-call periods among the ids, and how many */
    public StandbyRange standbyRange(int employeeId, Collection<Integer> ids) {
        var a = HS_TB_02010;
        var b = HS_TB_02011;
        return tenant.dsl()
                .select(min(a.DT_INICIAL), max(a.DT_FINAL), count())
                .from(a)
                .join(b)
                .on(b.FK_ID_02010.eq(a.PK_ID_02010).and(b.FK_ID_01170.eq(employeeId)))
                .where(a.PK_ID_02010.in(ids))
                .fetchOne(r -> new StandbyRange(
                        r.value1() == null ? null : r.value1().toLocalDate(),
                        r.value2() == null ? null : r.value2().toLocalDate(),
                        r.value3()));
    }

    public void deleteStandbyEmployee(int employeeId, Collection<Integer> ids) {
        tenant.dsl()
                .deleteFrom(HS_TB_02011)
                .where(HS_TB_02011.FK_ID_01170.eq(employeeId))
                .and(HS_TB_02011.FK_ID_02010.in(ids))
                .execute();
    }

    /** the periods among the ids that have no employee left */
    public void deleteOrphanStandby(Collection<Integer> ids) {
        var a = HS_TB_02010;
        var b = HS_TB_02011;
        tenant.dsl()
                .deleteFrom(a)
                .where(a.PK_ID_02010.in(ids))
                .and(notExists(selectOne().from(b).where(b.FK_ID_02010.eq(a.PK_ID_02010))))
                .execute();
    }

    /* ------------------------------------------------------------------ option lists */

    public List<OptionDTO> scheduleOptions() {
        var h = HS_TB_01140;
        return tenant.dsl()
                .select(h.CD_CODIGO, h.DS_DESCRICAO)
                .from(h)
                .where(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                .orderBy(h.CD_CODIGO)
                .fetch(r -> new OptionDTO(null, r.value1(), r.value2()));
    }

    public List<OptionDTO> parameterOptions() {
        var p = HS_TB_01120;
        return tenant.dsl()
                .select(p.PK_ID_01120, p.CD_COD_01120, p.DS_DESC_01120)
                .from(p)
                .where(coalesce(p.CK_EXCL_01120, inline(false)).isFalse())
                .orderBy(p.CD_COD_01120)
                .fetch(r -> new OptionDTO(r.value1(), r.value2(), r.value3()));
    }

    public List<OptionDTO> eventOptions() {
        var e = HS_TB_01100;
        return tenant.dsl()
                .select(e.PK_ID_01100, e.CD_COD_01100, e.DS_DESC_01100)
                .from(e)
                .where(coalesce(e.CH_EXCL_01100, inline(false)).isFalse())
                .orderBy(e.CD_COD_01100)
                .fetch(r -> new OptionDTO(r.value1(), r.value2(), r.value3()));
    }

    /** allowance justifications (hs_tb_01180) */
    public List<OptionDTO> justificationOptions() {
        var j = HS_TB_01180;
        return tenant.dsl()
                .select(j.PK_ID_HS_TB_01180, j.CD_COD_01180, j.DS_DESC_01180)
                .from(j)
                .where(coalesce(j.CK_EXCL_HS_TB_01100, inline(false)).isFalse())
                .orderBy(j.DS_DESC_01180)
                .fetch(r -> new OptionDTO(r.value1(), r.value2(), r.value3()));
    }

    /** reasons of a punch inclusion/correction (hs_tb_01210, fk_just_01310) */
    public List<OptionDTO> punchReasonOptions() {
        var j = HS_TB_01210;
        return tenant.dsl()
                .select(j.PK_ID_TB_01210, j.CD_COD_TB_01210, j.DS_DESC_TB_01210)
                .from(j)
                .where(coalesce(j.CK_EXCL_TB_01210, inline(false)).isFalse())
                .orderBy(j.DS_DESC_TB_01210)
                .fetch(r -> new OptionDTO(r.value1(), r.value2(), r.value3()));
    }

    /* ------------------------------------------------------------------ smart punch suggestions */

    private static final List<String> WEEKDAY_KEYS = List.of("dom", "seg", "ter", "qua", "qui", "sex", "sab");
    private static final List<String> PLANNED = List.of("entrada", "saidarefeicao", "entradarefeicao", "saida");

    /** the active schedules with entry, meal exit, meal return and exit (and their day reference) of each weekday */
    public List<SchedulePlan> schedulePlans() {
        var h = HS_TB_01140;
        List<Field<?>> fields = new ArrayList<>();
        fields.add(h.CD_CODIGO);
        for (String w : WEEKDAY_KEYS)
            for (String p : PLANNED) {
                fields.add(h.field("cd_" + w + "_" + p, Integer.class));
                fields.add(h.field("cd_" + w + "_" + p + "_referencia", Integer.class));
            }
        return tenant.dsl()
                .select(fields)
                .from(h)
                .where(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                .fetch(r -> {
                    Map<String, List<PlannedTime>> by = new java.util.LinkedHashMap<>();
                    for (String w : WEEKDAY_KEYS) {
                        List<PlannedTime> l = new ArrayList<>();
                        for (String p : PLANNED)
                            l.add(new PlannedTime(
                                    r.get("cd_" + w + "_" + p, Integer.class),
                                    r.get("cd_" + w + "_" + p + "_referencia", Integer.class)));
                        by.put(w, l);
                    }
                    return new SchedulePlan(r.get(h.CD_CODIGO), by);
                });
    }

    /** valid punches of the employee from 60 days before start to end, by date-time */
    public List<DayPunch> validPunches(int employeeId, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.DT_DATA_01310, t.DT_DTM_01310)
                .from(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.ST_TIP_01310.in(PunchType.validCodes()))
                .and(t.CK_EXCL_01310.isFalse())
                .and(t.DT_DATA_01310.ge(start.minusDays(60).atStartOfDay()))
                .and(t.DT_DATA_01310.lt(end.plusDays(1).atStartOfDay()))
                .orderBy(t.DT_DTM_01310)
                .fetch(r -> new DayPunch(r.value1().toLocalDate(), r.value2()));
    }

    public void simulationSavepoint() {
        tenant.dsl().savepoint(name(SIMULATION_SAVEPOINT)).execute();
    }

    public void simulationRollback() {
        tenant.dsl().rollback().toSavepoint(name(SIMULATION_SAVEPOINT)).execute();
    }

    /** calculated events with a positive total on the day, summed by description (simulation result) */
    public List<EventTotal> dayEventTotals(int employeeId, LocalDate day) {
        var a = HS_TB_01320;
        var e = HS_TB_01100;
        Field<BigDecimal> total = sum(a.CD_TOTAL_TB_01320);
        return tenant.dsl()
                .select(e.DS_DESC_01100, EVENT_KINDS.SUGGESTION_KIND, total)
                .from(a)
                .join(e)
                .on(e.PK_ID_01100.eq(a.FK_EVENTO_TB_01320))
                .leftJoin(EVENT_KINDS)
                .on(EVENT_KINDS.EVENT_ID.eq(e.PK_ID_01100))
                .where(a.FK_FUNC_TB_01320.eq(employeeId))
                .and(onDay(a.DT_MARC_TB_01320, day))
                .and(a.CD_TOTAL_TB_01320.gt(0))
                .groupBy(e.DS_DESC_01100, EVENT_KINDS.SUGGESTION_KIND)
                .fetch(r -> new EventTotal(
                        r.value1(),
                        r.value2(),
                        r.value3() == null ? 0 : r.value3().longValue()));
    }

    /* ------------------------------------------------------------------ helpers */

    /** day 00:00 <= t < next day 00:00 */
    private static Condition onDay(Field<LocalDateTime> f, LocalDate day) {
        return f.ge(day.atStartOfDay()).and(f.lt(day.plusDays(1).atStartOfDay()));
    }

    /** 0 = Sunday .. 6 = Saturday (EXTRACT(DOW)) */
    private static int weekday(LocalDate day) {
        return day.getDayOfWeek().getValue() % 7;
    }

    /** the activity of the day, 1 (normal day) when unknown */
    public static int activityOf(DayControl ctl) {
        return ctl == null || ctl.activity() == null ? 1 : ctl.activity();
    }

    /** a number as an untyped literal ('123', NULL): PostgreSQL resolves it to the parameter type of the routine */
    private static Field<String> arg(Number n) {
        return inline(n == null ? null : String.valueOf(n));
    }

    private static Field<LocalDateTime> timestamp(LocalDateTime t) {
        return DSL.val(t);
    }

    /** call routine(p1 => v1, p2 => v2, ...) */
    private void call(String routine, List<String> params, Field<?>... values) {
        DSLContext dsl = tenant.dsl();
        List<QueryPart> args = new ArrayList<>();
        for (int i = 0; i < params.size(); i++) args.add(DSL.field("{0} => {1}", name(params.get(i)), values[i]));
        dsl.query("call {0}({1})", name(routine), DSL.list(args)).execute();
    }
}

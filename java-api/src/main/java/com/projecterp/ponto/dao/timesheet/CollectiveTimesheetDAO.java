package com.projecterp.ponto.dao.timesheet;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EVENT_KINDS;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01320;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.stringAgg;
import static org.jooq.impl.DSL.sum;
import static org.jooq.impl.DSL.toChar;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.enums.PunchType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.springframework.stereotype.Repository;

/*
 * The collective timesheet (read only): employees of the filter, days with a missing punch or an odd number of valid
 * punches (hs_tb_01310) and the calculated events of the period (hs_tb_01320). jOOQ only.
 */
@Repository
@RequiredArgsConstructor
public class CollectiveTimesheetDAO {
    private static final String TIME_FORMAT = "HH24:MI";

    private final TenantDsl tenant;

    /** an employee of the filter */
    public record Person(Integer id, String name, Long badge, Integer companyId, String department) {}

    /** a day of an employee: valid punches, missing marks, the valid times and the activity of the day */
    public record PunchDay(Integer employeeId, LocalDate day, int valid, int missing, String times, Integer activity) {}

    /** an event of a day summed, with its stored inconsistency_kind (event_kinds; null = not classified) */
    public record DayEvent(
            Integer employeeId,
            LocalDate day,
            Integer eventId,
            String description,
            String inconsistencyKind,
            long minutes) {}

    /** active employees (not deleted, not dismissed) of the company/department/role, in the caller's scope */
    public List<Person> people(Integer companyId, Integer departmentId, Integer roleId, Collection<Integer> companies) {
        var p = HS_TB_01170;
        var d = HS_TB_01060;
        Condition c = PersonConditions.activePerson(p).and(PersonConditions.companyScope(p, companies));
        if (companyId != null) c = c.and(p.FK_EMPR_HS_TB_01170.eq(companyId));
        if (departmentId != null) c = c.and(p.FK_DPT_HS_TB_01170.eq(departmentId));
        if (roleId != null) c = c.and(p.FK_CARG_HS_TB_01170.eq(roleId));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        d.DS_DES_TB_01060)
                .from(p)
                .leftJoin(d)
                .on(d.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .where(c)
                .fetch(r -> new Person(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** per employee and day: valid punches, F marks, the valid times ("HH:MI HH:MI") and the activity (type X) */
    public List<PunchDay> punchDays(Collection<Integer> employees, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        Condition valid = t.ST_TIP_01310.in(PunchType.validCodes());
        Field<LocalDate> day = t.DT_DATA_01310.cast(LocalDate.class);
        return tenant.dsl()
                .select(
                        t.FK_FUNC_01170,
                        day,
                        count().filterWhere(valid),
                        count().filterWhere(t.ST_TIP_01310.eq(PunchType.MISSING.value())),
                        stringAgg(toChar(t.DT_DTM_01310, TIME_FORMAT), " ")
                                .orderBy(t.DT_DTM_01310)
                                .filterWhere(valid),
                        max(t.CD_ATV_01310).filterWhere(t.ST_TIP_01310.eq(PunchType.DAY_CONTROL.value())))
                .from(t)
                .where(t.FK_FUNC_01170.in(employees))
                .and(t.CK_EXCL_01310.isFalse())
                .and(t.DT_DATA_01310.ge(start.atStartOfDay()))
                .and(t.DT_DATA_01310.lt(end.plusDays(1).atStartOfDay()))
                .groupBy(t.FK_FUNC_01170, day)
                .fetch(r -> new PunchDay(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    /** calculated events with a positive total, per employee, day and event */
    public List<DayEvent> events(Collection<Integer> employees, LocalDate start, LocalDate end) {
        var r = HS_TB_01320;
        var e = HS_TB_01100;
        Field<LocalDate> day = r.DT_MARC_TB_01320.cast(LocalDate.class);
        Field<BigDecimal> minutes = sum(r.CD_TOTAL_TB_01320);
        return tenant.dsl()
                .select(
                        r.FK_FUNC_TB_01320,
                        day,
                        e.PK_ID_01100,
                        e.DS_DESC_01100,
                        EVENT_KINDS.INCONSISTENCY_KIND,
                        minutes)
                .from(r)
                .join(e)
                .on(e.PK_ID_01100.eq(r.FK_EVENTO_TB_01320))
                .leftJoin(EVENT_KINDS)
                .on(EVENT_KINDS.EVENT_ID.eq(e.PK_ID_01100))
                .where(r.FK_FUNC_TB_01320.in(employees))
                .and(r.DT_MARC_TB_01320.ge(start.atStartOfDay()))
                .and(r.DT_MARC_TB_01320.lt(end.plusDays(1).atStartOfDay()))
                .and(r.CD_TOTAL_TB_01320.gt(0))
                .groupBy(r.FK_FUNC_TB_01320, day, e.PK_ID_01100, e.DS_DESC_01100, EVENT_KINDS.INCONSISTENCY_KIND)
                .fetch(x -> new DayEvent(
                        x.value1(),
                        x.value2(),
                        x.value3(),
                        x.value4(),
                        x.value5(),
                        x.value6() == null ? 0 : x.value6().longValue()));
    }
}

package com.projecterp.ponto.dao.personsextra;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01330;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01331;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * Rosters (hs_tb_01330) and their day sequence (hs_tb_01331) in the session's tenant. A roster is never deleted: it is
 * marked as excluded. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class RostersDAO {
    /* defaults of a new roster (DSR, overtime table days), as the Saturno creates them */
    private static final int DEFAULT_DSR_DAY_OFF = 0;
    private static final int DEFAULT_DSR_HOLIDAY = 0;
    private static final int DEFAULT_MONDAY_TO_FRIDAY = 1;
    private static final int DEFAULT_SATURDAY = 6;
    private static final int DEFAULT_SUNDAY = 0;
    private static final int DEFAULT_DSR_VACATION = 0;
    private static final int DEFAULT_DSR_LEAVE = 0;

    private final TenantDsl tenant;

    /** a roster of the list: active employees on it */
    public record RosterSummaryRow(
            Integer id,
            Integer code,
            String description,
            LocalDateTime start,
            Integer workDays,
            Integer restDays,
            int activeEmployeeCount) {}

    /** a roster with its options (the flags in the order of RosterFlags) */
    public record RosterRow(
            Integer id,
            Integer code,
            String description,
            LocalDateTime start,
            Integer baseHours,
            boolean dsr,
            boolean restDayOff,
            boolean nightShiftBonus,
            boolean holidayAsNormalDay,
            boolean sundayAsNormalDay,
            boolean absenceOnHoliday,
            boolean vacationAsNormalDay,
            boolean compensatedBridge) {}

    /** a day of the sequence: order, schedule (worked day), type T/F/D and the schedule code/description */
    public record RosterDayRow(
            Integer order, Integer scheduleId, String type, Integer scheduleCode, String scheduleDescription) {}

    public List<RosterSummaryRow> list() {
        var e = HS_TB_01330;
        var p = HS_TB_01170;
        var people = field(selectCount()
                .from(p)
                .where(p.FK_SCAL_HS_TB_01140.eq(e.PK_ID_TB_01330))
                .and(PersonConditions.activePerson(p)));
        return tenant.dsl()
                .select(
                        e.PK_ID_TB_01330,
                        e.CD_COD_TB_01330,
                        e.DS_DESC_TB_01330,
                        e.DT_INI_TB_01330,
                        e.CD_TRAB_TB_01330,
                        e.CD_DESC_TB_01330,
                        people)
                .from(e)
                .where(coalesce(e.CK_EXCL_TB_01330, inline(false)).isFalse())
                .orderBy(e.CD_COD_TB_01330)
                .fetch(r -> new RosterSummaryRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7() == null ? 0 : r.value7()));
    }

    /** a roster (also an excluded one, as before); null when there is none */
    public RosterRow find(int id) {
        var e = HS_TB_01330;
        return tenant.dsl()
                .select(
                        e.PK_ID_TB_01330,
                        e.CD_COD_TB_01330,
                        e.DS_DESC_TB_01330,
                        e.DT_INI_TB_01330,
                        e.CD_HBASE_TB_01330,
                        e.CK_DSR_TB_01330,
                        e.CK_FODES_TB_01330,
                        e.CK_ADCN_TB_01330,
                        e.CK_CFRDNOR_TB_01330,
                        e.CK_CDOMSNF_TB_01330,
                        e.CK_CONS_FALTA_FERIADO,
                        e.CK_CONS_FER_DIA_NORMAL,
                        e.CK_CONS_PONTE_COMPENS)
                .from(e)
                .where(e.PK_ID_TB_01330.eq(id))
                .fetchOne(r -> new RosterRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        Boolean.TRUE.equals(r.value6()),
                        Boolean.TRUE.equals(r.value7()),
                        Boolean.TRUE.equals(r.value8()),
                        Boolean.TRUE.equals(r.value9()),
                        Boolean.TRUE.equals(r.value10()),
                        Boolean.TRUE.equals(r.value11()),
                        Boolean.TRUE.equals(r.value12()),
                        Boolean.TRUE.equals(r.value13())));
    }

    public List<RosterDayRow> days(int rosterId) {
        var d = HS_TB_01331;
        var h = HS_TB_01140;
        return tenant.dsl()
                .select(d.CD_INDC_TB_01331, d.CD_ID_HOR_TB_01331, d.DS_COD_TB_01331, h.CD_CODIGO, h.DS_DESCRICAO)
                .from(d)
                .leftJoin(h)
                .on(h.PK_ID_01140.eq(d.CD_ID_HOR_TB_01331))
                .where(d.FK_ESCL_TB_01330.eq(rosterId))
                .orderBy(d.CD_INDC_TB_01331)
                .fetch(r -> new RosterDayRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** another roster (not excluded) already has the code */
    public boolean codeTaken(int code, int excludeId) {
        var e = HS_TB_01330;
        return tenant.dsl()
                .fetchExists(
                        e,
                        e.CD_COD_TB_01330
                                .eq(code)
                                .and(coalesce(e.CK_EXCL_TB_01330, inline(false)).isFalse())
                                .and(e.PK_ID_TB_01330.ne(excludeId)));
    }

    /** the values of a roster save: code, description, cycle start, work/rest day counts, base hours and the flags */
    public record RosterValues(
            int code,
            String description,
            LocalDate start,
            int workDays,
            int restDays,
            int baseHours,
            boolean dsr,
            boolean restDayOff,
            boolean nightShiftBonus,
            boolean holidayAsNormalDay,
            boolean sundayAsNormalDay,
            boolean absenceOnHoliday,
            boolean vacationAsNormalDay,
            boolean compensatedBridge) {}

    /** a new roster with the system defaults; returns the id */
    public Integer insert(RosterValues v) {
        var e = HS_TB_01330;
        return tenant.dsl()
                .insertInto(e)
                .set(e.CD_COD_TB_01330, v.code())
                .set(e.DS_DESC_TB_01330, v.description())
                .set(e.DT_INI_TB_01330, v.start().atStartOfDay())
                .set(e.CD_TRAB_TB_01330, v.workDays())
                .set(e.CD_DESC_TB_01330, v.restDays())
                .set(e.CD_HBASE_TB_01330, v.baseHours())
                .set(e.CK_DSR_TB_01330, v.dsr())
                .set(e.CK_FODES_TB_01330, v.restDayOff())
                .set(e.CK_ADCN_TB_01330, v.nightShiftBonus())
                .set(e.CK_CFRDNOR_TB_01330, v.holidayAsNormalDay())
                .set(e.CK_CDOMSNF_TB_01330, v.sundayAsNormalDay())
                .set(e.CK_CONS_FALTA_FERIADO, v.absenceOnHoliday())
                .set(e.CK_CONS_FER_DIA_NORMAL, v.vacationAsNormalDay())
                .set(e.CK_CONS_PONTE_COMPENS, v.compensatedBridge())
                .set(e.CD_DSR_FOLG_TB_01330, DEFAULT_DSR_DAY_OFF)
                .set(e.CD_DSR_FER_TB_01330, DEFAULT_DSR_HOLIDAY)
                .set(e.CD_SEG_SEX_TB_01330, DEFAULT_MONDAY_TO_FRIDAY)
                .set(e.CD_SAB_TB_01330, DEFAULT_SATURDAY)
                .set(e.CD_DOM_TB_01330, DEFAULT_SUNDAY)
                .set(e.CD_DSR_FERIAS, DEFAULT_DSR_VACATION)
                .set(e.CD_DSR_AFASTAMENTO, DEFAULT_DSR_LEAVE)
                .set(e.CK_EXCL_TB_01330, false)
                .set(e.DT_CRIAC_TB_01330, currentLocalDateTime())
                .returningResult(e.PK_ID_TB_01330)
                .fetchOne(e.PK_ID_TB_01330);
    }

    public void update(int id, RosterValues v) {
        var e = HS_TB_01330;
        tenant.dsl()
                .update(e)
                .set(e.CD_COD_TB_01330, v.code())
                .set(e.DS_DESC_TB_01330, v.description())
                .set(e.DT_INI_TB_01330, v.start().atStartOfDay())
                .set(e.CD_TRAB_TB_01330, v.workDays())
                .set(e.CD_DESC_TB_01330, v.restDays())
                .set(e.CD_HBASE_TB_01330, v.baseHours())
                .set(e.CK_DSR_TB_01330, v.dsr())
                .set(e.CK_FODES_TB_01330, v.restDayOff())
                .set(e.CK_ADCN_TB_01330, v.nightShiftBonus())
                .set(e.CK_CFRDNOR_TB_01330, v.holidayAsNormalDay())
                .set(e.CK_CDOMSNF_TB_01330, v.sundayAsNormalDay())
                .set(e.CK_CONS_FALTA_FERIADO, v.absenceOnHoliday())
                .set(e.CK_CONS_FER_DIA_NORMAL, v.vacationAsNormalDay())
                .set(e.CK_CONS_PONTE_COMPENS, v.compensatedBridge())
                .where(e.PK_ID_TB_01330.eq(id))
                .execute();
    }

    public void deleteDays(int rosterId) {
        tenant.dsl()
                .deleteFrom(HS_TB_01331)
                .where(HS_TB_01331.FK_ESCL_TB_01330.eq(rosterId))
                .execute();
    }

    /** a day of the sequence (1-based order); the schedule is null on a day off without one */
    public void insertDay(int order, int rosterId, Integer scheduleId, String type) {
        var d = HS_TB_01331;
        tenant.dsl()
                .insertInto(d)
                .set(d.CD_INDC_TB_01331, order)
                .set(d.FK_ESCL_TB_01330, rosterId)
                .set(d.CD_ID_HOR_TB_01331, scheduleId)
                .set(d.DS_COD_TB_01331, type)
                .set(d.DT_CRIAC_TB_01330, currentLocalDateTime())
                .execute();
    }

    /** active employees (not deleted, not dismissed) on the roster */
    public int activeEmployees(int rosterId) {
        var p = HS_TB_01170;
        return tenant.dsl().fetchCount(p, p.FK_SCAL_HS_TB_01140.eq(rosterId).and(PersonConditions.activePerson(p)));
    }

    public void exclude(int id) {
        tenant.dsl()
                .update(HS_TB_01330)
                .set(HS_TB_01330.CK_EXCL_TB_01330, true)
                .where(HS_TB_01330.PK_ID_TB_01330.eq(id))
                .execute();
    }
}

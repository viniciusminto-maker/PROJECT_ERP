package com.projecterp.ponto.dao.routines;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01171;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.length;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.selectOne;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * Routines menu (Routines -> recalculation, AFD import, daily point): the employees of the filters, the raw punches of
 * the AFD (hs_tb_01311), the physical clocks (reps_api) and the punch count around a day. jOOQ only (TenantDsl); the
 * transaction is the service's. The day cleanup is in CleanupDAO and the allowance schedules in AllowanceSchedulesDAO.
 */
@Repository
@RequiredArgsConstructor
public class RoutinesDAO {
    /** hs_tb_01171 situation that dismisses an employee */
    private static final String DISMISSED_SITUATION = "Desligado";

    private final TenantDsl tenant;

    /** an active employee with his company and the start of the company's open period */
    public record EmployeeRow(Integer id, String name, Long badge, Integer companyId, LocalDate openPeriodStart) {}

    /** an employee of the daily point with his department */
    public record DailyEmployeeRow(Integer id, String name, Long badge, String department) {}

    /** NSR already stored for a clock series: the number and its stored width */
    public record StoredNsr(long nsr, int width) {}

    /** PIS and CPF (digits) of a not deleted employee, for the AFD punch owners */
    public record EmployeeDocumentRow(Integer id, Long pis, String cpf, Integer companyId) {}

    /** a raw punch to store: NSR (padded), PIS or CPF, date-time */
    public record RawPunch(String nsr, Long pis, String cpf, LocalDateTime dateTime) {}

    /**
     * Active employees (not deleted, not dismissed) of the filters, by name: company, employees, calendar and the caller's
     * companies (null = all).
     */
    public List<EmployeeRow> activeEmployees(
            Integer companyId, Collection<Integer> employeeIds, Integer calendarId, Collection<Integer> scope) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        e.DT_FCH_INI_TB_01050)
                .from(p)
                .join(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(companyId == null ? noCondition() : p.FK_EMPR_HS_TB_01170.eq(companyId))
                .and(employeeIds == null || employeeIds.isEmpty() ? noCondition() : p.PK_ID_HS_TB_01170.in(employeeIds))
                .and(calendarId == null ? noCondition() : p.FK_CALN_HS_TB_01130.eq(calendarId))
                .and(PersonConditions.companyScope(p, scope))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new EmployeeRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5() == null ? null : r.value5().toLocalDate()));
    }

    /* ---------------- AFD import ---------------- */

    /** the numeric NSRs already stored for the series, with the width they were stored with */
    public List<StoredNsr> storedNsrs(String serial) {
        var t = HS_TB_01311;
        return tenant.dsl()
                .select(t.NM_NSR_TB_01311, length(t.NM_NSR_TB_01311))
                .from(t)
                .where(t.NM_SER_TB_01311.eq(serial))
                .and(t.NM_NSR_TB_01311.collate(name("C")).likeRegex("^[0-9]+$"))
                .fetch(r -> new StoredNsr(Long.parseLong(r.value1()), r.value2()));
    }

    /** PIS and CPF (only digits) of the employees not deleted */
    public List<EmployeeDocumentRow> employeeDocuments() {
        var p = HS_TB_01170;
        var f = HS_TB_01175;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.NM_PIS_HS_TB_01170, f.DS_CPF_NUMERO, p.FK_EMPR_HS_TB_01170)
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .fetch(r -> new EmployeeDocumentRow(
                        r.value1(),
                        r.value2(),
                        r.value3() == null ? "" : r.value3().replaceAll("[^0-9]", ""),
                        r.value4()));
    }

    /** transaction lock of the series NSR (two imports of the same clock never interleave) */
    public void lockSerial(String serial) {
        tenant.dsl()
                .select(DSL.function(
                        name("pg_advisory_xact_lock"),
                        Object.class,
                        DSL.function(name("hashtext"), Integer.class, DSL.val("nsr:" + serial))))
                .fetch();
    }

    /** stores the raw punches of the AFD that are not stored yet (same series and NSR) */
    public void insertRawPunches(String serial, String model, List<RawPunch> punches) {
        var t = HS_TB_01311;
        var dsl = tenant.dsl();
        List<org.jooq.Query> inserts = new java.util.ArrayList<>();
        for (RawPunch p : punches) {
            var x = HS_TB_01311.as("x");
            inserts.add(dsl.insertInto(
                            t,
                            t.NM_NSR_TB_01311,
                            t.NM_SER_TB_01311,
                            t.NM_PIS_TB_01311,
                            t.CPF,
                            t.NM_CPF,
                            t.DT_MARC_TB_01311,
                            t.DS_FABR_TB_01311,
                            t.DS_MODE_TB_01311,
                            t.DT_GRAV_TB_01311,
                            t.DT_STATUS_IMPORT)
                    .select(DSL.select(
                                    DSL.val(p.nsr()),
                                    DSL.val(serial),
                                    DSL.val(p.pis()),
                                    DSL.val(p.cpf()),
                                    DSL.val(p.cpf()),
                                    DSL.val(p.dateTime()),
                                    DSL.val("AFD"),
                                    DSL.val(model),
                                    currentLocalDateTime(),
                                    DSL.val(false))
                            .whereNotExists(selectOne()
                                    .from(x)
                                    .where(x.NM_SER_TB_01311.eq(serial))
                                    .and(x.NM_NSR_TB_01311.eq(p.nsr())))));
        }
        if (!inserts.isEmpty()) dsl.batch(inserts).execute();
    }

    /* ---------------- daily point ---------------- */

    /**
     * Employees of the company on the day: not deleted, admitted until the day, and active or dismissed on/after the day;
     * by name, inside the caller's companies.
     */
    public List<DailyEmployeeRow> dailyEmployees(int companyId, LocalDate day, Collection<Integer> scope) {
        var p = HS_TB_01170;
        var d = HS_TB_01060;
        var s = HS_TB_01171;
        Condition dismissedFromDay = DSL.exists(selectOne()
                .from(s)
                .where(s.FK_FUNC_TB_01171.eq(p.PK_ID_HS_TB_01170))
                .and(s.DS_SITAC_TB_01171.eq(DISMISSED_SITUATION))
                .and(coalesce(s.CK_EXCL_01171, inline(false)).isFalse())
                .and(s.CD_HATE_TB_01171.ge(day.atStartOfDay())));
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, d.DS_DES_TB_01060)
                .from(p)
                .leftJoin(d)
                .on(d.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .where(p.FK_EMPR_HS_TB_01170.eq(companyId))
                .and(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(PersonConditions.companyScope(p, scope))
                .and(coalesce(p.CK_DESL_01170, inline(false)).isFalse().or(dismissedFromDay))
                .and(p.DT_ADMS_HS_TB_01170
                        .isNull()
                        .or(p.DT_ADMS_HS_TB_01170.lt(day.plusDays(1).atStartOfDay())))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new DailyEmployeeRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** punch rows of the employee from the day before to the day after the day */
    public int punchCountAround(int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .fetchCount(
                        t,
                        t.FK_FUNC_01170
                                .eq(employeeId)
                                .and(t.DT_DTM_01310.ge(day.minusDays(1).atStartOfDay()))
                                .and(t.DT_DTM_01310.lt(day.plusDays(2).atStartOfDay())));
    }
}

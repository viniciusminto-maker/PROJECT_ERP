package com.projecterp.ponto.dao.dashboard;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01320;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01340;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.sum;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.springframework.stereotype.Repository;

/*
 * Management dashboard (read only): the events (hs_tb_01100) with their nature (hs_tb_01340), the calculated events
 * (hs_tb_01320) of a period and the salaries of the people (hs_tb_01170), in the session's tenant. jOOQ only.
 */
@Repository
@RequiredArgsConstructor
public class DashboardDAO {
    private final TenantDsl tenant;

    public record EventRow(
            Integer id, String description, String nature, BigDecimal factor, boolean medicalCertificate) {}

    public record TotalRow(Integer employeeId, Integer eventId, int minutes, int days) {}

    public record DayRow(LocalDate date, Integer employeeId, Integer eventId, int minutes) {}

    public record SalaryRow(Integer employeeId, BigDecimal salary, Integer monthlyMinutes) {}

    public List<EventRow> events() {
        var e = HS_TB_01100;
        var n = HS_TB_01340;
        return tenant.dsl()
                .select(
                        e.PK_ID_01100,
                        e.DS_DESC_01100,
                        n.ST_TIPO_TB_01340,
                        coalesce(e.NR_FTO_01100, BigDecimal.ZERO),
                        field(coalesce(e.FL_ATESTADO, inline(false))
                                .isTrue()
                                .or(coalesce(e.CK_ATESTADO, inline(false)).isTrue())))
                .from(e)
                .leftJoin(n)
                .on(n.FK_IDEVEN_TB_01100.eq(e.PK_ID_01100))
                .fetch(r ->
                        new EventRow(r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5())));
    }

    /** minutes and distinct days per employee and event in [start, end] */
    public List<TotalRow> totals(LocalDate start, LocalDate end, Collection<Integer> companies) {
        var c = HS_TB_01320;
        return tenant.dsl()
                .select(
                        c.FK_FUNC_TB_01320,
                        c.FK_EVENTO_TB_01320,
                        sum(c.CD_TOTAL_TB_01320).cast(Integer.class),
                        countDistinct(c.DT_MARC_TB_01320.cast(LocalDate.class)))
                .from(c)
                .where(period(start, end, companies))
                .groupBy(c.FK_FUNC_TB_01320, c.FK_EVENTO_TB_01320)
                .fetch(r -> new TotalRow(r.value1(), r.value2(), zeroIfNull(r.value3()), zeroIfNull(r.value4())));
    }

    /** minutes per day, employee and event in [start, end] */
    public List<DayRow> daily(LocalDate start, LocalDate end, Collection<Integer> companies) {
        var c = HS_TB_01320;
        var day = c.DT_MARC_TB_01320.cast(LocalDate.class);
        return tenant.dsl()
                .select(
                        day,
                        c.FK_FUNC_TB_01320,
                        c.FK_EVENTO_TB_01320,
                        sum(c.CD_TOTAL_TB_01320).cast(Integer.class))
                .from(c)
                .where(period(start, end, companies))
                .groupBy(day, c.FK_FUNC_TB_01320, c.FK_EVENTO_TB_01320)
                .fetch(r -> new DayRow(r.value1(), r.value2(), r.value3(), zeroIfNull(r.value4())));
    }

    public List<SalaryRow> salaries() {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        coalesce(p.VL_SAL_HS_TB_01170, BigDecimal.ZERO),
                        nullif(p.CD_BASE_HORASMES, inline(0)))
                .from(p)
                .fetch(r -> new SalaryRow(r.value1(), r.value2(), r.value3()));
    }

    /** the period (whole days) and the caller's companies (null = all) */
    private static Condition period(LocalDate start, LocalDate end, Collection<Integer> companies) {
        var c = HS_TB_01320;
        var p = HS_TB_01170;
        Condition when = c.DT_MARC_TB_01320
                .ge(start.atStartOfDay())
                .and(c.DT_MARC_TB_01320.lt(end.plusDays(1).atStartOfDay()));
        if (companies == null) return when;
        return when.and(c.FK_FUNC_TB_01320.in(
                select(p.PK_ID_HS_TB_01170).from(p).where(PersonConditions.companyScope(p, companies))));
    }

    private static int zeroIfNull(Integer v) {
        return v == null ? 0 : v;
    }
}

package com.projecterp.ponto.dao.calculation;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01171;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01900;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.calculation.TimeCalculationDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * The app's time calculation: company of the employee (name, CNPJ), admission, the closed periods of the employee
 * (hs_tb_01900), his situations (hs_tb_01171) and the hour bank of the time card (function
 * relatorio_espelho_ponto_retorna_bancohoras, a jOOQ template with bound values: the Saturno functions are not generated).
 */
@Repository
@RequiredArgsConstructor
public class TimeCalculationDAO {
    private final TenantDsl tenant;

    /** company of the employee: trade name (or corporate name) and the raw CNPJ */
    public record CompanyRow(String name, String cnpj) {}

    /** a summarized period of the employee (grouped later: per start, the latest saved) */
    public record ClosedPeriodRow(LocalDate start, LocalDate end, LocalDateTime savedAt) {}

    public CompanyRow company(int employeeId) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(e.DS_NM_TB_01050, e.DS_RZ_TB_01050, e.DS_CNPJ_TB_01050)
                .from(p)
                .join(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(r -> new CompanyRow(
                        r.value1() == null || r.value1().isEmpty() ? r.value2() : r.value1(), r.value3()));
    }

    public LocalDate admission(int employeeId) {
        LocalDateTime a = tenant.dsl()
                .select(HS_TB_01170.DT_ADMS_HS_TB_01170)
                .from(HS_TB_01170)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(HS_TB_01170.DT_ADMS_HS_TB_01170);
        return a == null ? null : a.toLocalDate();
    }

    /** the hour bank of the time card (minutes); null when the function returns nothing */
    public TimeCalculationDTO.HourBank hourBank(LocalDate start, LocalDate end, int employeeId) {
        var fn = table(
                "relatorio_espelho_ponto_retorna_bancohoras(p_pesonalizacao_bancodehoras => 'A', p_data_inicio => {0},"
                        + " p_data_final => {1}, p_funcionario => {2}, p_id_usuario => NULL)",
                val(start.atStartOfDay()), val(end.atTime(LocalTime.of(23, 59, 59))), val(employeeId));
        Field<BigDecimal> previous = field(name("saldo_anterior"), SQLDataType.NUMERIC);
        Field<BigDecimal> credit = field(name("credito"), SQLDataType.NUMERIC);
        Field<BigDecimal> debit = field(name("debito"), SQLDataType.NUMERIC);
        Field<BigDecimal> balance = field(name("saldo"), SQLDataType.NUMERIC);
        return tenant.dsl()
                .select(previous, credit, debit, balance)
                .from(fn)
                .limit(1)
                .fetchOne(r -> new TimeCalculationDTO.HourBank(
                        num(r.value1()), num(r.value2()), num(r.value3()), num(r.value4())));
    }

    private static double num(BigDecimal v) {
        return v == null ? 0 : v.doubleValue();
    }

    /** periods summarized for the employee that start before the open one */
    public List<ClosedPeriodRow> closedPeriods(int employeeId, LocalDate currentStart) {
        var r = HS_TB_01900;
        Field<LocalDate> start = r.DT_INICIO_TB_01900.cast(LocalDate.class);
        Field<LocalDate> end = r.DT_FECHA_TB_01900.cast(LocalDate.class);
        return tenant.dsl()
                .select(start, end, r.DT_GRAV_TB_01900)
                .from(r)
                .where(r.FK_ID_TB_01170.eq(employeeId))
                .and(start.lt(currentStart))
                .and(end.ge(start))
                .fetch(x -> new ClosedPeriodRow(x.value1(), x.value2(), x.value3()));
    }

    /** situations (vacation, leave, certificate...) that touch the period, by start */
    public List<TimeCalculationDTO.Situation> situations(int employeeId, LocalDate start, LocalDate end) {
        var s = HS_TB_01171;
        var j = HS_TB_01180;
        Field<LocalDateTime> from = coalesce(s.CD_HDE_TB_01171, s.CD_HATE_TB_01171);
        Field<LocalDateTime> to = coalesce(s.CD_HATE_TB_01171, s.CD_HDE_TB_01171);
        return tenant.dsl()
                .select(s.DS_SITAC_TB_01171, s.CD_HDE_TB_01171, s.CD_HATE_TB_01171, j.DS_DESC_01180, s.DS_JUST_TB_01180)
                .from(s)
                .leftJoin(j)
                .on(j.PK_ID_HS_TB_01180.eq(s.FK_JUST_TB_01180))
                .where(s.FK_FUNC_TB_01171.eq(employeeId))
                .and(coalesce(s.CK_EXCL_01171, inline(false)).isFalse())
                .and(from.le(end.atStartOfDay()))
                .and(to.ge(start.atStartOfDay()))
                .orderBy(from)
                .fetch(r -> new TimeCalculationDTO.Situation(
                        r.value1(), date(r.value2()), date(r.value3()), blank(r.value4()), blank(r.value5())));
    }

    private static LocalDate date(LocalDateTime t) {
        return t == null ? null : t.toLocalDate();
    }

    private static String blank(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}

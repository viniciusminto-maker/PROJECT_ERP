package com.projecterp.ponto.dao.fiscal;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.AFD_REPP_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Fiscal files of the Portaria 671 (REPs with punches, AEJ and the rebuilt AFD of the physical clocks). The REP-P ARP
 * itself is in ArpDAO. The AEJ comes from the Saturno routine prc_aej_arquivo (a plpgsql table function, not generated
 * by jOOQ: the only template here, with bound values); it creates temporary tables, so the service rolls it back.
 */
@Repository
@RequiredArgsConstructor
public class FiscalDAO {
    private final TenantDsl tenant;

    /** a series with raw punches (hs_tb_01311) */
    public record PunchSeriesRow(
            String serial, String manufacturer, String model, long punches, LocalDate first, LocalDate last) {}

    /** a REP-P series in the ARP: punches (type 7), records, last NSR, first and last day */
    public record ArpSeriesRow(String serial, long punches, long records, Long nsr, LocalDate first, LocalDate last) {}

    /** an employee of the company: PIS and CPF digits */
    public record PersonDocsRow(Integer employeeId, Long pis, String cpf) {}

    /** a raw punch of a clock with its owner (the first active bond that received it) */
    public record ClockPunchRow(
            String nsr,
            Long pis,
            String cpf,
            LocalDateTime punchTime,
            LocalDateTime recordedAt,
            String manufacturer,
            String model,
            Integer employeeId) {}

    /** AEJ routine answer: the file text, or the error message */
    public record AejRow(String result, String message) {}

    public List<PunchSeriesRow> punchSeries() {
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(
                        m.NM_SER_TB_01311,
                        max(m.DS_FABR_TB_01311),
                        max(m.DS_MODE_TB_01311),
                        count(),
                        min(m.DT_MARC_TB_01311),
                        max(m.DT_MARC_TB_01311))
                .from(m)
                .groupBy(m.NM_SER_TB_01311)
                .orderBy(max(m.DT_MARC_TB_01311).desc())
                .fetch(r -> new PunchSeriesRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), day(r.value5()), day(r.value6())));
    }

    public List<ArpSeriesRow> arpSeries() {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(
                        a.DS_SERIE,
                        count().filterWhere(a.NM_TIPO.eq((short) 7)),
                        count(),
                        max(a.NM_NSR),
                        min(a.DT_REF),
                        max(a.DT_REF))
                .from(a)
                .groupBy(a.DS_SERIE)
                .fetch(r -> new ArpSeriesRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), day(r.value5()), day(r.value6())));
    }

    /** highest NSR of a physical clock */
    public Long maxClockNsr(String serial) {
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(max(m.NM_NSR_TB_01311.cast(SQLDataType.BIGINT)))
                .from(m)
                .where(m.NM_SER_TB_01311.eq(serial))
                .fetchOne(0, Long.class);
    }

    /** AEJ of the company in the period (the caller's transaction is rolled back afterwards) */
    public AejRow aej(int companyId, LocalDate start, LocalDate end) {
        Field<String> result = DSL.field(name("result"), String.class);
        Field<String> message = DSL.field(name("message"), String.class);
        return tenant.dsl()
                .select(result, message)
                .from(table(
                        "{0}(p_id_empresa => {1}, p_data_inicial => {2}, p_data_final => {3}, p_split => false)",
                        name("prc_aej_arquivo"),
                        val(companyId),
                        val(start.atStartOfDay()),
                        val(end.atTime(23, 59, 59))))
                .fetchOne(r -> new AejRow(r.value1(), r.value2()));
    }

    /** employees of the company: PIS and CPF digits (to identify the punches) */
    public List<PersonDocsRow> companyPeople(int companyId) {
        var p = HS_TB_01170;
        var f = HS_TB_01175;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.NM_PIS_HS_TB_01170, f.DS_CPF_NUMERO)
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(p.FK_EMPR_HS_TB_01170.eq(companyId))
                .fetch(r -> new PersonDocsRow(
                        r.value1(),
                        r.value2(),
                        r.value3() == null ? "" : r.value3().replaceAll("\\D", "")));
    }

    /** raw punches of the clock in the period, by NSR; owner = the first active bond that received the punch */
    public List<ClockPunchRow> clockPunches(String serial, LocalDate start, LocalDate end) {
        Map<String, Integer> owners = owners(serial);
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(
                        m.NM_NSR_TB_01311,
                        m.NM_PIS_TB_01311,
                        coalesce(nullif(m.CPF, ""), nullif(m.NM_CPF, "")),
                        m.DT_MARC_TB_01311,
                        m.DT_GRAV_TB_01311,
                        m.DS_FABR_TB_01311,
                        m.DS_MODE_TB_01311)
                .from(m)
                .where(m.NM_SER_TB_01311.eq(serial))
                .and(m.DT_MARC_TB_01311.ge(start.atStartOfDay()))
                .and(m.DT_MARC_TB_01311.lt(end.plusDays(1).atStartOfDay()))
                .orderBy(m.NM_NSR_TB_01311.cast(SQLDataType.BIGINT))
                .fetch(r -> new ClockPunchRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        owners.get(r.value1())));
    }

    /** NSR -> the first bond (not deleted first, then the oldest row) that received the punch of the series */
    private Map<String, Integer> owners(String serial) {
        var t = HS_TB_01310;
        Map<String, Integer> out = new LinkedHashMap<>();
        tenant.dsl()
                .select(t.NM_NSR_01310, t.FK_FUNC_01170)
                .from(t)
                .where(t.NM_SER_01310.eq(serial))
                .and(t.NM_NSR_01310.isNotNull())
                .orderBy(t.NM_NSR_01310, coalesce(t.CK_EXCL_01310, inline(false)), t.PK_ID_01310)
                .fetch()
                .forEach(r -> out.putIfAbsent(r.value1(), r.value2()));
        return out;
    }

    private static LocalDate day(LocalDateTime t) {
        return t == null ? null : t.toLocalDate();
    }
}

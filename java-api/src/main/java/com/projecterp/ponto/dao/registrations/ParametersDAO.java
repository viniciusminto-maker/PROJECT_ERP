package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01121;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.registrations.ParameterSummaryDTO;
import com.projecterp.ponto.enums.ParameterEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

/*
 * Calculation parameters (hs_tb_01120, Saturno table) and their hour bank rules (hs_tb_01121) in the session's tenant.
 * The columns of each screen field are here (the service only sees ParameterRow). A deleted parameter keeps its row
 * (ck_excl_01120). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class ParametersDAO {
    /** hs_tb_01120.fk_id_01030: the Saturno user that owns the row; the API writes 1 (ADR-004) */
    private static final int SATURNO_OWNER = 1;

    private final TenantDsl tenant;

    /** the event column of each event field of the screen */
    private static final Map<ParameterEvent, TableField<Record, Integer>> EVENT_COLUMNS = eventColumns();

    private static Map<ParameterEvent, TableField<Record, Integer>> eventColumns() {
        var p = HS_TB_01120;
        Map<ParameterEvent, TableField<Record, Integer>> m = new EnumMap<>(ParameterEvent.class);
        m.put(ParameterEvent.NORMAL_HOURS, p.FK_HN_01120);
        m.put(ParameterEvent.NIGHT_NORMAL_HOURS, p.FK_HN_NOT_01120);
        m.put(ParameterEvent.ABSENCES, p.FK_HF_01120);
        m.put(ParameterEvent.MEAL_LATENESS, p.FK_HAR_01120);
        m.put(ParameterEvent.LATENESS, p.FK_HA_01120);
        m.put(ParameterEvent.EARLY_LEAVE, p.FK_SA_01120);
        m.put(ParameterEvent.NIGHT_PREMIUM, p.FK_AN_01120);
        m.put(ParameterEvent.WEEKLY_REST, p.FK_DSR_01120);
        m.put(ParameterEvent.WEEKLY_REST_DEDUCTED, p.FK_HDSRD_01120);
        m.put(ParameterEvent.COMPENSATION_COMPLEMENT, p.FK_CC_01120);
        m.put(ParameterEvent.COMPENSATION_CREDIT, p.FK_CRC_01120);
        m.put(ParameterEvent.COMPENSATION_DEBIT, p.FK_DBC_01120);
        m.put(ParameterEvent.ABSENCE_COMPLEMENT, p.FK_CPF_01120);
        m.put(ParameterEvent.CREDIT_HOURS, p.FK_HC_01120);
        m.put(ParameterEvent.NIGHT_CREDIT_HOURS, p.FK_HCN_01120);
        m.put(ParameterEvent.DEBIT_HOURS, p.FK_HD_01120);
        m.put(ParameterEvent.VACATION, p.FK_FERS_01120);
        m.put(ParameterEvent.LEAVE, p.FK_AFAST_01120);
        m.put(ParameterEvent.NOTICE_PERIOD, p.PK_AVISOPR_01120);
        m.put(ParameterEvent.MATERNITY, p.FK_MATER_01120);
        m.put(ParameterEvent.REST_11H, p.PK_APITR11_01120);
        m.put(ParameterEvent.IN_ITINERE, p.PK_HS_INTIN_01120);
        m.put(ParameterEvent.STANDBY, p.PK_SOB_AVIS_01120);
        m.put(ParameterEvent.WEEKLY_REST_REFLEX, p.FK_RDSR_01120);
        m.put(ParameterEvent.REST_35H, p.FK_INT_35H_01120);
        m.put(ParameterEvent.MEAL_COMPLEMENT, p.FK_COMPL_REF_01120);
        return m;
    }

    /** tab "Cálculos": options, minutes, overtime type flags, night premium rules and overtime tables */
    public record CalculationValues(
            Boolean freeDayBreakTracking,
            Boolean preCalculationFm,
            Boolean fullBreakPayment,
            Boolean automaticBreak,
            Boolean nightPremiumOnOvertime,
            Boolean nightPremiumDeductsBreak,
            Boolean nightPremiumUntilWorkdayEnd,
            Boolean nightPremiumToleranceAtEnds,
            Boolean workedWeeklyRest,
            Boolean rest11h,
            Boolean rest35h,
            Integer cltBreakDeductionAbove,
            Integer freeDayMinimum,
            Integer freeDayBreakAboveA,
            Integer freeDayBreakDeductA,
            Integer freeDayBreakAboveB,
            Integer freeDayBreakDeductB,
            Integer nightPremiumStart,
            Integer nightPremiumEnd,
            Integer nightPremiumTolerance,
            boolean overtimeEntryDay,
            boolean overtimePunchDay,
            boolean overtimeWholeFreeDay,
            Integer breakDeductionType,
            Integer workdayEndLimitHour,
            Integer rest35hCondition,
            Integer dayTableId,
            Integer nightTableId) {}

    /** tab "Mensal" */
    public record MonthlyValues(
            String vacationType,
            String leaveType,
            String cascadeType,
            String hourlyCalculation,
            Integer dayOffTolerance,
            Integer holidayTolerance,
            boolean weeklyRestDiscountAll) {}

    /** tab "Banco de horas" (without the rules) */
    public record HourBankValues(
            boolean transferCredit,
            boolean transferDebit,
            BigDecimal creditPercentage,
            BigDecimal debitPercentage,
            Integer creditLimit,
            Integer debitLimit,
            Integer tolerance,
            String customization,
            LocalDate cycleStart,
            Integer creditValidity,
            String creditValidityType,
            Integer debitValidity,
            String debitValidityType,
            String accountingType) {}

    /** a parameter as stored (id ignored on writes) */
    public record ParameterRow(
            Integer id,
            Integer code,
            String description,
            Map<ParameterEvent, Integer> events,
            CalculationValues calculations,
            MonthlyValues monthly,
            HourBankValues hourBank) {}

    /** an hour bank rule: C credit / D debit */
    public record RuleRow(
            String type, Integer origin, BigDecimal percentage, Integer destination, Integer excess, boolean show) {}

    private static Condition notDeleted() {
        return coalesce(HS_TB_01120.CK_EXCL_01120, inline(false)).isFalse();
    }

    private static ParameterRow row(Record r) {
        var p = HS_TB_01120;
        Map<ParameterEvent, Integer> events = new EnumMap<>(ParameterEvent.class);
        EVENT_COLUMNS.forEach((k, c) -> events.put(k, r.get(c)));
        LocalDateTime cycle = r.get(p.DT_INICIO_CICLO);
        return new ParameterRow(
                r.get(p.PK_ID_01120),
                r.get(p.CD_COD_01120),
                r.get(p.DS_DESC_01120),
                events,
                new CalculationValues(
                        r.get(p.CK_APHIDL_01120),
                        r.get(p.CK_FMMOSTR_01120),
                        r.get(p.CK_PAG_INTEG_INT),
                        r.get(p.CK_HIAT_01120),
                        r.get(p.CK_CANSHN_01120),
                        r.get(p.CK_DCINTER_01120),
                        r.get(p.CK_ADCN_FINJ_01120),
                        r.get(p.FL_DESC_TOL_AD_NOT_EXT),
                        r.get(p.CK_GERA_DSR_TRABALHADO),
                        r.get(p.CK_APITR11_01120),
                        r.get(p.CK_INT_DESC_35_HORAS),
                        r.get(p.CD_CLT_INTR_01120),
                        r.get(p.CD_MINDIL_01120),
                        r.get(p.CD_APHIDL_DC_1_01120),
                        r.get(p.CD_APHIDL_DS_1_01120),
                        r.get(p.CD_APHIDL_DC_2_01120),
                        r.get(p.CD_APHIDL_DS_2_01120),
                        r.get(p.CD_INI_ADCN_01120),
                        r.get(p.CD_FIM_ADCN_01120),
                        r.get(p.CD_TLHE),
                        Boolean.TRUE.equals(r.get(p.CK_AP_HEINT_01120)),
                        Boolean.TRUE.equals(r.get(p.CK_INTERJCHET_01120)),
                        Boolean.TRUE.equals(r.get(p.CK_INTERJCHEDL_01120)),
                        r.get(p.VL_DESCONTO_INT),
                        r.get(p.HR_LIM_AD_NOT_FIM_JORN),
                        r.get(p.VL_SIT_INT_DES_35_HOR),
                        r.get(p.FK_TDHEX_HS_TB_01190),
                        r.get(p.FK_TNHEX_HS_TB_01190)),
                new MonthlyValues(
                        r.get(p.ST_FERIAS_ME_PE_01120),
                        r.get(p.ST_AFASTA_ME_PE_01120),
                        r.get(p.ST_CASCAT_ME_PE_01120),
                        r.get(p.ST_CAL_CBH_01120),
                        r.get(p.CD_DSR_FOL_01120),
                        r.get(p.CD_DSR_FEL_01120),
                        Boolean.TRUE.equals(r.get(p.CK_DSR_DESCONTA_TODOS))),
                new HourBankValues(
                        Boolean.TRUE.equals(r.get(p.CK_TRANS_CR_01120)),
                        Boolean.TRUE.equals(r.get(p.CK_TRANS_DP_01120)),
                        r.get(p.NM_PORC_CR_01120),
                        r.get(p.NM_PORC_DP_01120),
                        r.get(p.CD_HOR_CR_01120),
                        r.get(p.CD_HOR_DP_01120),
                        r.get(p.CD_CICLO_01120),
                        r.get(p.ST_BANCODEHORAS_PERSONALIZACAO),
                        cycle == null ? null : cycle.toLocalDate(),
                        r.get(p.NM_VALIDADE_CRED),
                        r.get(p.CH_TIPO_CRED),
                        r.get(p.NM_VALIDADE_DEB),
                        r.get(p.CH_TIPO_DEB),
                        r.get(p.CH_TIPO_CONTAB)));
    }

    /** column -> value of what the screen edits */
    private static Map<Field<?>, Object> values(ParameterRow v) {
        var p = HS_TB_01120;
        Map<Field<?>, Object> m = new LinkedHashMap<>();
        m.put(p.CD_COD_01120, v.code());
        m.put(p.DS_DESC_01120, v.description());
        EVENT_COLUMNS.forEach((k, c) -> m.put(c, v.events().get(k)));
        CalculationValues c = v.calculations();
        m.put(p.CK_APHIDL_01120, c.freeDayBreakTracking());
        m.put(p.CK_FMMOSTR_01120, c.preCalculationFm());
        m.put(p.CK_PAG_INTEG_INT, c.fullBreakPayment());
        m.put(p.CK_HIAT_01120, c.automaticBreak());
        m.put(p.CK_CANSHN_01120, c.nightPremiumOnOvertime());
        m.put(p.CK_DCINTER_01120, c.nightPremiumDeductsBreak());
        m.put(p.CK_ADCN_FINJ_01120, c.nightPremiumUntilWorkdayEnd());
        m.put(p.FL_DESC_TOL_AD_NOT_EXT, c.nightPremiumToleranceAtEnds());
        m.put(p.CK_GERA_DSR_TRABALHADO, c.workedWeeklyRest());
        m.put(p.CK_APITR11_01120, c.rest11h());
        m.put(p.CK_INT_DESC_35_HORAS, c.rest35h());
        m.put(p.CD_CLT_INTR_01120, c.cltBreakDeductionAbove());
        m.put(p.CD_MINDIL_01120, c.freeDayMinimum());
        m.put(p.CD_APHIDL_DC_1_01120, c.freeDayBreakAboveA());
        m.put(p.CD_APHIDL_DS_1_01120, c.freeDayBreakDeductA());
        m.put(p.CD_APHIDL_DC_2_01120, c.freeDayBreakAboveB());
        m.put(p.CD_APHIDL_DS_2_01120, c.freeDayBreakDeductB());
        m.put(p.CD_INI_ADCN_01120, c.nightPremiumStart());
        m.put(p.CD_FIM_ADCN_01120, c.nightPremiumEnd());
        m.put(p.CD_TLHE, c.nightPremiumTolerance());
        m.put(p.CK_AP_HEINT_01120, c.overtimeEntryDay());
        m.put(p.CK_INTERJCHET_01120, c.overtimePunchDay());
        m.put(p.CK_INTERJCHEDL_01120, c.overtimeWholeFreeDay());
        m.put(p.VL_DESCONTO_INT, c.breakDeductionType());
        m.put(p.HR_LIM_AD_NOT_FIM_JORN, c.workdayEndLimitHour());
        m.put(p.VL_SIT_INT_DES_35_HOR, c.rest35hCondition());
        m.put(p.FK_TDHEX_HS_TB_01190, c.dayTableId());
        m.put(p.FK_TNHEX_HS_TB_01190, c.nightTableId());
        MonthlyValues mo = v.monthly();
        m.put(p.ST_FERIAS_ME_PE_01120, mo.vacationType());
        m.put(p.ST_AFASTA_ME_PE_01120, mo.leaveType());
        m.put(p.ST_CASCAT_ME_PE_01120, mo.cascadeType());
        m.put(p.ST_CAL_CBH_01120, mo.hourlyCalculation());
        m.put(p.CD_DSR_FOL_01120, mo.dayOffTolerance());
        m.put(p.CD_DSR_FEL_01120, mo.holidayTolerance());
        // only "true" is written: empty stays as in every parameter made before (deducts one weekly rest per week)
        m.put(p.CK_DSR_DESCONTA_TODOS, mo.weeklyRestDiscountAll() ? Boolean.TRUE : null);
        HourBankValues h = v.hourBank();
        m.put(p.CK_TRANS_CR_01120, h.transferCredit());
        m.put(p.CK_TRANS_DP_01120, h.transferDebit());
        m.put(p.NM_PORC_CR_01120, h.creditPercentage());
        m.put(p.NM_PORC_DP_01120, h.debitPercentage());
        m.put(p.CD_HOR_CR_01120, h.creditLimit());
        m.put(p.CD_HOR_DP_01120, h.debitLimit());
        m.put(p.CD_CICLO_01120, h.tolerance());
        m.put(p.ST_BANCODEHORAS_PERSONALIZACAO, h.customization());
        m.put(p.DT_INICIO_CICLO, h.cycleStart() == null ? null : h.cycleStart().atStartOfDay());
        m.put(p.NM_VALIDADE_CRED, h.creditValidity());
        m.put(p.CH_TIPO_CRED, h.creditValidityType());
        m.put(p.NM_VALIDADE_DEB, h.debitValidity());
        m.put(p.CH_TIPO_DEB, h.debitValidityType());
        m.put(p.CH_TIPO_CONTAB, h.accountingType());
        return m;
    }

    /** the parameters not deleted with their active employees, by code */
    public List<ParameterSummaryDTO> list() {
        var p = HS_TB_01120;
        var f = HS_TB_01170;
        Field<Integer> people = field(selectCount()
                .from(f)
                .where(f.FK_PRD_HS_TB_01120.eq(p.PK_ID_01120))
                .and(PersonConditions.activePerson(f)));
        return tenant.dsl()
                .select(p.PK_ID_01120, p.CD_COD_01120, p.DS_DESC_01120, people)
                .from(p)
                .where(notDeleted())
                .orderBy(p.CD_COD_01120)
                .fetch(r -> new ParameterSummaryDTO(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** a parameter (deleted or not); null when there is none */
    public ParameterRow find(int id) {
        return tenant.dsl()
                .selectFrom(HS_TB_01120)
                .where(HS_TB_01120.PK_ID_01120.eq(id))
                .fetchOne(ParametersDAO::row);
    }

    /** the parameters not deleted, by code */
    public List<ParameterRow> active() {
        return tenant.dsl()
                .selectFrom(HS_TB_01120)
                .where(notDeleted())
                .orderBy(HS_TB_01120.CD_COD_01120)
                .fetch(ParametersDAO::row);
    }

    /** the first parameter, deleted or not (a deleted one keeps its rules): the last resort model of a new one */
    public ParameterRow first() {
        return tenant.dsl()
                .selectFrom(HS_TB_01120)
                .orderBy(HS_TB_01120.PK_ID_01120)
                .limit(1)
                .fetchOne(ParametersDAO::row);
    }

    public boolean exists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01120, HS_TB_01120.PK_ID_01120.eq(id));
    }

    /** another parameter not deleted with this code */
    public boolean codeInUse(int code, int exceptId) {
        var p = HS_TB_01120;
        return tenant.dsl()
                .fetchExists(p, p.CD_COD_01120.eq(code).and(notDeleted()).and(p.PK_ID_01120.ne(exceptId)));
    }

    public int nextCode() {
        Integer c = tenant.dsl()
                .select(coalesce(max(HS_TB_01120.CD_COD_01120), inline(0)).plus(1))
                .from(HS_TB_01120)
                .fetchOne(0, Integer.class);
        return c == null ? 1 : c;
    }

    /** other parameters not deleted that use the day overtime table */
    public int countOthersUsingDayTable(int tableId, int exceptParameterId) {
        var p = HS_TB_01120;
        return tenant.dsl()
                .fetchCount(
                        p,
                        p.FK_TDHEX_HS_TB_01190
                                .eq(tableId)
                                .and(p.PK_ID_01120.ne(exceptParameterId))
                                .and(notDeleted()));
    }

    /** a new parameter with the fixed values of a parameter created by the API; its id */
    public int insert(ParameterRow v) {
        var p = HS_TB_01120;
        Map<Field<?>, Object> m = values(v);
        m.put(p.FK_ID_01030, SATURNO_OWNER);
        m.put(p.CK_EXCL_01120, false);
        m.put(p.CD_DSR_FAM_01120, 0);
        m.put(p.CD_DSR_FAD_01120, 0);
        m.put(p.ST_DSR_MEN_SEM_01120, "M");
        m.put(p.DT_CRIC_01120, currentLocalDateTime());
        return tenant.dsl().insertInto(p).set(m).returningResult(p.PK_ID_01120).fetchOne(p.PK_ID_01120);
    }

    public void update(int id, ParameterRow v) {
        tenant.dsl()
                .update(HS_TB_01120)
                .set(values(v))
                .where(HS_TB_01120.PK_ID_01120.eq(id))
                .execute();
    }

    /** the parameter leaves the lists (the row stays) */
    public void markDeleted(int id) {
        tenant.dsl()
                .update(HS_TB_01120)
                .set(HS_TB_01120.CK_EXCL_01120, true)
                .where(HS_TB_01120.PK_ID_01120.eq(id))
                .execute();
    }

    /* ---------------- hour bank rules (hs_tb_01121) ---------------- */
    /** the rules by type and order */
    public List<RuleRow> rules(int parameterId) {
        var r = HS_TB_01121;
        return tenant.dsl()
                .select(
                        r.ST_TIP_01121,
                        r.FK_ORIGEM_01121,
                        r.NM_ORIG_PORC_01121,
                        r.FK_DESTIN_01121,
                        r.FK_EXCEDN_01121,
                        r.CK_COLUMN_PERC)
                .from(r)
                .where(r.FK_ID_01120.eq(parameterId))
                .orderBy(r.ST_TIP_01121, r.CD_ORDN_01121)
                .fetch(x -> new RuleRow(
                        x.value1(), x.value2(), x.value3(), x.value4(), x.value5(), Boolean.TRUE.equals(x.value6())));
    }

    public void deleteRules(int parameterId) {
        tenant.dsl()
                .deleteFrom(HS_TB_01121)
                .where(HS_TB_01121.FK_ID_01120.eq(parameterId))
                .execute();
    }

    public void insertRule(int parameterId, int order, RuleRow rule) {
        var r = HS_TB_01121;
        tenant.dsl()
                .insertInto(r)
                .set(r.FK_ID_01120, parameterId)
                .set(r.CD_ORDN_01121, order)
                .set(r.FK_ORIGEM_01121, rule.origin())
                .set(r.NM_ORIG_PORC_01121, rule.percentage())
                .set(r.FK_DESTIN_01121, rule.destination())
                .set(r.FK_EXCEDN_01121, rule.excess())
                .set(r.ST_TIP_01121, rule.type())
                .set(r.CK_COLUMN_PERC, rule.show())
                .execute();
    }
}

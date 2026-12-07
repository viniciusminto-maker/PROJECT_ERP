package com.projecterp.ponto.services.registrations;

import static com.projecterp.ponto.services.registrations.RegistrationRules.hhmm;
import static com.projecterp.ponto.services.registrations.RegistrationRules.invalid;
import static com.projecterp.ponto.services.registrations.RegistrationRules.minutes;

import com.projecterp.ponto.dao.registrations.ParametersDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.registrations.EventRefDTO;
import com.projecterp.ponto.dtos.registrations.HourBankRuleDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableDTO;
import com.projecterp.ponto.dtos.registrations.ParameterCalculationsDTO;
import com.projecterp.ponto.dtos.registrations.ParameterDTO;
import com.projecterp.ponto.dtos.registrations.ParameterHourBankDTO;
import com.projecterp.ponto.dtos.registrations.ParameterMonthlyDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSummaryDTO;
import com.projecterp.ponto.enums.ParameterEvent;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Calculation parameters (Registrations -> Parameters, with the hour bank): list, detail, create, save and delete (only
 * without active employees). The screen sends the whole parameter: the events (the required ones must exist), the
 * calculation options and times, the monthly options, the hour bank and its rules (rewritten from zero) and, when edited
 * on the same screen, the day and night overtime tables. Same messages as before.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ParametersService {
    /** cd_clt_intr_01120 when empty: the CLT break deduction above 6 hours */
    static final int DEFAULT_CLT_BREAK = 360;

    /** the largest percentage of the hour bank */
    static final BigDecimal MAX_PERCENTAGE = BigDecimal.valueOf(1000);

    /** the largest hour bank tolerance (minutes) */
    static final int MAX_TOLERANCE = 1440;

    /** the night premium end-of-workday limit hour when empty */
    static final int DEFAULT_LIMIT_HOUR = 1;

    private final ParametersDAO parameters;
    private final RegistrationEventsDAO events;
    private final RegistrationLookupsDAO lookups;
    private final OvertimeTablesService overtime;

    @Transactional(readOnly = true)
    public List<ParameterSummaryDTO> list() {
        return parameters.list();
    }

    @Transactional(readOnly = true)
    public ParameterDTO getById(int id) {
        ParametersDAO.ParameterRow p = parameters.find(id);
        if (p == null) throw new NotFoundException("Parâmetro não encontrado.");
        return toDTO(p);
    }

    @Transactional
    public SaveResultDTO create(ParameterSaveDTO body, CredentialsDTO who) {
        int id = save(body, 0);
        log.info("Parameter {} created by {}", id, who.login());
        return new SaveResultDTO(id, "Parâmetro cadastrado com sucesso.");
    }

    @Transactional
    public SaveResultDTO update(int id, ParameterSaveDTO body) {
        if (!parameters.exists(id)) throw new NotFoundException("Parâmetro não encontrado.");
        save(body, id);
        return new SaveResultDTO(id, "Parâmetro atualizado com sucesso.");
    }

    @Transactional
    public MessageDTO delete(int id) {
        int n = lookups.countActiveEmployees(RegistrationType.PARAMETER, id);
        if (n != 0)
            throw new BusinessException("Não é possível excluir: " + n + " pessoa(s) ativa(s) usam este parâmetro.");
        parameters.markDeleted(id);
        return new MessageDTO("Parâmetro excluído.");
    }

    /* ---------------- stored row -> screen ---------------- */

    ParameterDTO toDTO(ParametersDAO.ParameterRow p) {
        Map<Integer, RegistrationEventsDAO.EventRow> byId = new HashMap<>();
        for (RegistrationEventsDAO.EventRow e : events.events(false)) byId.put(e.id(), e);
        Map<String, EventRefDTO> ev = new LinkedHashMap<>();
        for (ParameterEvent k : ParameterEvent.values())
            ev.put(k.key(), event(byId, p.events().get(k)));
        List<HourBankRuleDTO> credits = new ArrayList<>();
        List<HourBankRuleDTO> debits = new ArrayList<>();
        for (ParametersDAO.RuleRow r : parameters.rules(p.id())) {
            HourBankRuleDTO x = new HourBankRuleDTO(
                    r.type(),
                    event(byId, r.origin()),
                    r.percentage() == null ? BigDecimal.ZERO : r.percentage(),
                    event(byId, r.destination()),
                    event(byId, r.excess()),
                    r.show());
            if ("C".equals(r.type())) credits.add(x);
            if ("D".equals(r.type())) debits.add(x);
        }
        return new ParameterDTO(
                p.id(),
                p.code(),
                p.description(),
                ev,
                calculations(p.calculations()),
                monthly(p.monthly()),
                hourBank(p.hourBank(), credits, debits),
                overtime.load(p.calculations().dayTableId()),
                overtime.load(p.calculations().nightTableId()));
    }

    /** an event of a field; a deleted/unknown one keeps its id with "(evento excluído)" */
    private static EventRefDTO event(Map<Integer, RegistrationEventsDAO.EventRow> byId, Integer id) {
        if (id == null || id == 0) return null;
        RegistrationEventsDAO.EventRow e = byId.get(id);
        return e != null
                ? EventRefDTO.of(id, e.code(), e.description())
                : EventRefDTO.of(id, null, "(evento excluído)");
    }

    private static ParameterCalculationsDTO calculations(ParametersDAO.CalculationValues c) {
        return new ParameterCalculationsDTO(
                c.freeDayBreakTracking(),
                c.preCalculationFm(),
                c.fullBreakPayment(),
                c.automaticBreak(),
                c.nightPremiumOnOvertime(),
                c.nightPremiumDeductsBreak(),
                c.nightPremiumUntilWorkdayEnd(),
                c.nightPremiumToleranceAtEnds(),
                c.workedWeeklyRest(),
                c.rest11h(),
                c.rest35h(),
                hhmm(c.cltBreakDeductionAbove()),
                hhmm(c.freeDayMinimum()),
                hhmm(c.freeDayBreakAboveA()),
                hhmm(c.freeDayBreakDeductA()),
                hhmm(c.freeDayBreakAboveB()),
                hhmm(c.freeDayBreakDeductB()),
                hhmm(c.nightPremiumStart()),
                hhmm(c.nightPremiumEnd()),
                hhmm(c.nightPremiumTolerance()),
                c.overtimeWholeFreeDay() ? "wholeFreeDay" : c.overtimePunchDay() ? "punchDay" : "entryDay",
                Integer.valueOf(2).equals(c.breakDeductionType()) ? 2 : 1,
                c.workdayEndLimitHour() == null ? DEFAULT_LIMIT_HOUR : c.workdayEndLimitHour(),
                c.rest35hCondition(),
                c.dayTableId(),
                c.nightTableId());
    }

    private static ParameterMonthlyDTO monthly(ParametersDAO.MonthlyValues m) {
        return new ParameterMonthlyDTO(
                orDefault(m.vacationType(), "M"),
                orDefault(m.leaveType(), "M"),
                orDefault(m.cascadeType(), "M"),
                orDefault(m.hourlyCalculation(), "H"),
                hhmm(m.dayOffTolerance()),
                hhmm(m.holidayTolerance()),
                m.weeklyRestDiscountAll());
    }

    private static ParameterHourBankDTO hourBank(
            ParametersDAO.HourBankValues h, List<HourBankRuleDTO> credits, List<HourBankRuleDTO> debits) {
        return new ParameterHourBankDTO(
                h.transferCredit(),
                h.transferDebit(),
                h.creditPercentage(),
                h.debitPercentage(),
                hhmm(Objects.requireNonNullElse(h.creditLimit(), RegistrationRules.HOUR_BANK_MAX)),
                hhmm(Objects.requireNonNullElse(h.debitLimit(), RegistrationRules.HOUR_BANK_MAX)),
                Objects.requireNonNullElse(h.tolerance(), 0),
                orDefault(h.customization(), "A"),
                h.cycleStart(),
                Objects.requireNonNullElse(h.creditValidity(), 0),
                orDefault(h.creditValidityType(), ""),
                Objects.requireNonNullElse(h.debitValidity(), 0),
                orDefault(h.debitValidityType(), ""),
                orDefault(h.accountingType(), ""),
                credits,
                debits);
    }

    private static String orDefault(String v, String d) {
        return v == null || v.isEmpty() ? d : v;
    }

    /* ---------------- screen -> stored row (checks) ---------------- */

    /** checks and saves the parameter (id 0 = new) with its rules; its id */
    int save(ParameterSaveDTO b, int id) {
        Integer code = b.code();
        if (!RegistrationRules.validCode(code))
            throw invalid("Informe o código do parâmetro (número maior que zero).", "code");
        String description = RegistrationRules.text(b.description(), 100);
        if (description == null) throw invalid("Informe a descrição do parâmetro.", "description");
        if (parameters.codeInUse(code, id))
            throw invalid("Já existe outro parâmetro com o código " + code + ".", "code");
        Map<ParameterEvent, Integer> ev = events(b.events());
        ParameterCalculationsDTO c = b.calculations() == null ? emptyCalculations() : b.calculations();
        ParametersDAO.CalculationValues calc = calculationValues(c);
        ParametersDAO.MonthlyValues monthly = monthlyValues(b.monthly());
        ParameterHourBankDTO h = b.hourBank() == null ? emptyHourBank() : b.hourBank();
        ParametersDAO.HourBankValues bank = hourBankValues(h);
        calc = withTables(calc, b, c);
        ParametersDAO.ParameterRow row =
                new ParametersDAO.ParameterRow(null, code, description, ev, calc, monthly, bank);
        int saved = id;
        if (id != 0) parameters.update(id, row);
        else saved = parameters.insert(row);
        saveRules(saved, h);
        return saved;
    }

    /** tab Eventos: one event per field (the required ones must be informed) */
    private Map<ParameterEvent, Integer> events(Map<String, EventRefDTO> input) {
        Map<ParameterEvent, Integer> out = new EnumMap<>(ParameterEvent.class);
        for (ParameterEvent k : ParameterEvent.values()) {
            EventRefDTO e = input == null ? null : input.get(k.key());
            Integer id = e == null || e.eventId() == null || e.eventId() == 0 ? null : e.eventId();
            if (id == null && k.requiredLabel() != null)
                throw invalid("Aba Eventos: informe o evento de \"" + k.requiredLabel() + "\".", "events." + k.key());
            overtime.checkEvent(id, "Aba Eventos – " + k.legacyKey());
            out.put(k, id);
        }
        return out;
    }

    private static ParameterCalculationsDTO emptyCalculations() {
        return new ParameterCalculationsDTO(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null);
    }

    private static ParameterHourBankDTO emptyHourBank() {
        return new ParameterHourBankDTO(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static Integer hour(String value, String legacyKey, String key) {
        return minutes(value, "Aba Cálculos – " + legacyKey, "calculations." + key);
    }

    /** tab Cálculos: options, times, night premium and overtime type */
    private static ParametersDAO.CalculationValues calculationValues(ParameterCalculationsDTO c) {
        Integer clt = hour(c.cltBreakDeductionAbove(), "cltDescontaIntervaloAcima", "cltBreakDeductionAbove");
        Integer freeDayMinimum = hour(c.freeDayMinimum(), "minimoDiaLivre", "freeDayMinimum");
        Integer aboveA = hour(c.freeDayBreakAboveA(), "intervaloDiaLivreAcimaA", "freeDayBreakAboveA");
        Integer deductA = hour(c.freeDayBreakDeductA(), "intervaloDiaLivreDescontaA", "freeDayBreakDeductA");
        Integer aboveB = hour(c.freeDayBreakAboveB(), "intervaloDiaLivreAcimaB", "freeDayBreakAboveB");
        Integer deductB = hour(c.freeDayBreakDeductB(), "intervaloDiaLivreDescontaB", "freeDayBreakDeductB");
        Integer nightStart = hour(c.nightPremiumStart(), "anInicio", "nightPremiumStart");
        Integer nightEnd = hour(c.nightPremiumEnd(), "anFim", "nightPremiumEnd");
        Integer tolerance = hour(c.nightPremiumTolerance(), "anTolerancia", "nightPremiumTolerance");
        if (nightStart == null || nightEnd == null)
            throw invalid(
                    "Aba Cálculos: informe início e fim do adicional noturno (padrão 22:00 às 05:00).",
                    "calculations.nightPremiumStart");
        String type = c.overtimeType();
        if (!"entryDay".equals(type) && !"punchDay".equals(type) && !"wholeFreeDay".equals(type)) type = "entryDay";
        int limit =
                c.nightPremiumWorkdayEndLimitHour() == null ? DEFAULT_LIMIT_HOUR : c.nightPremiumWorkdayEndLimitHour();
        if (limit < 0 || limit > 23) throw invalid("Aba Cálculos: hora limite do adicional noturno inválida.");
        Integer rest35 = c.rest35hCondition() == null ? null : (c.rest35hCondition() == 1 ? 1 : 0);
        return new ParametersDAO.CalculationValues(
                c.freeDayBreakTracking(),
                c.preCalculationFm(),
                c.fullBreakPayment(),
                c.automaticBreak(),
                c.nightPremiumOnOvertime(),
                c.nightPremiumDeductsBreak(),
                c.nightPremiumUntilWorkdayEnd(),
                c.nightPremiumToleranceAtEnds(),
                c.workedWeeklyRest(),
                c.rest11h(),
                c.rest35h(),
                clt == null ? DEFAULT_CLT_BREAK : clt,
                freeDayMinimum,
                aboveA,
                deductA,
                aboveB,
                deductB,
                nightStart,
                nightEnd,
                tolerance == null ? 0 : tolerance,
                type.equals("entryDay"),
                type.equals("punchDay"),
                type.equals("wholeFreeDay"),
                Integer.valueOf(2).equals(c.nightPremiumBreakDeductionType()) ? 2 : 1,
                limit,
                rest35,
                c.dayOvertimeTableId(),
                c.nightOvertimeTableId());
    }

    /** tab Mensal */
    private static ParametersDAO.MonthlyValues monthlyValues(ParameterMonthlyDTO m) {
        ParameterMonthlyDTO x = m == null ? new ParameterMonthlyDTO(null, null, null, null, null, null, null) : m;
        return new ParametersDAO.MonthlyValues(
                "P".equals(x.vacationType()) ? "P" : "M",
                "P".equals(x.leaveType()) ? "P" : "M",
                "S".equals(x.cascadeType()) ? "S" : "M",
                "A".equals(x.hourlyCalculation()) ? "A" : "H",
                minutes(
                        x.weeklyRestDayOffTolerance(),
                        "Aba Mensal – tolerância DSR folga",
                        "monthly.weeklyRestDayOffTolerance"),
                minutes(
                        x.weeklyRestHolidayTolerance(),
                        "Aba Mensal – tolerância DSR feriado",
                        "monthly.weeklyRestHolidayTolerance"),
                Boolean.TRUE.equals(x.weeklyRestDiscountAll()));
    }

    /** a percentage of the hour bank: empty = none, 0 to 1000 */
    static BigDecimal percentage(BigDecimal v, String caption) {
        if (v == null) return null;
        if (v.signum() < 0 || v.compareTo(MAX_PERCENTAGE) > 0)
            throw invalid("Banco de horas: " + caption + " inválido.");
        return v;
    }

    /** tab Banco de horas: transfers, percentages, limits, cycle, validity and accounting */
    private static ParametersDAO.HourBankValues hourBankValues(ParameterHourBankDTO h) {
        BigDecimal creditPct = percentage(h.creditPercentage(), "percentual de crédito");
        BigDecimal debitPct = percentage(h.debitPercentage(), "percentual de débito");
        Integer creditLimit = minutes(
                h.creditLimit(),
                "Banco de horas – limite de crédito",
                "hourBank.creditLimit",
                false,
                RegistrationRules.HOUR_BANK_MAX);
        Integer debitLimit = minutes(
                h.debitLimit(),
                "Banco de horas – limite de débito",
                "hourBank.debitLimit",
                false,
                RegistrationRules.HOUR_BANK_MAX);
        int tolerance = h.tolerance() == null ? 0 : h.tolerance();
        if (tolerance < 0 || tolerance > MAX_TOLERANCE)
            throw invalid("Banco de horas: tolerância deve ficar entre 0 e 1440 minutos.");
        String customization = "H".equals(h.customization()) ? "H" : "A";
        if (customization.equals("H") && h.cycleStart() == null)
            throw invalid("Banco de horas progressivo: informe a data inicial do ciclo.", "hourBank.cycleStart");
        Integer creditValidity = h.creditValidity() == null || h.creditValidity() == 0 ? null : h.creditValidity();
        Integer debitValidity = h.debitValidity() == null || h.debitValidity() == 0 ? null : h.debitValidity();
        String creditType = creditValidity == null ? null : validityType(h.creditValidityType());
        String debitType = debitValidity == null ? null : validityType(h.debitValidityType());
        if (creditValidity != null && creditType == null)
            throw invalid("Banco de horas: escolha dias, meses ou anos na validade do crédito.");
        if (debitValidity != null && debitType == null)
            throw invalid("Banco de horas: escolha dias, meses ou anos na validade do débito.");
        String accounting = "P".equals(h.accountingType()) ? "P" : "D".equals(h.accountingType()) ? "D" : null;
        return new ParametersDAO.HourBankValues(
                Boolean.TRUE.equals(h.transferCredit()),
                Boolean.TRUE.equals(h.transferDebit()),
                creditPct,
                debitPct,
                creditLimit == null ? RegistrationRules.HOUR_BANK_MAX : creditLimit,
                debitLimit == null ? RegistrationRules.HOUR_BANK_MAX : debitLimit,
                tolerance,
                customization,
                h.cycleStart(),
                creditValidity,
                creditType,
                debitValidity,
                debitType,
                accounting);
    }

    private static String validityType(String v) {
        return "A".equals(v) || "M".equals(v) || "D".equals(v) ? v : null;
    }

    private static boolean edited(OvertimeTableDTO t) {
        return t != null && (t.code() != null && t.code() != 0 || t.id() != null && t.id() != 0);
    }

    /** the overtime tables edited on the same screen are saved here; otherwise the ids chosen */
    ParametersDAO.CalculationValues withTables(
            ParametersDAO.CalculationValues calc, ParameterSaveDTO b, ParameterCalculationsDTO c) {
        Integer day = edited(b.dayOvertimeTable())
                ? Integer.valueOf(overtime.save(b.dayOvertimeTable(), "D"))
                : c.dayOvertimeTableId();
        Integer night = edited(b.nightOvertimeTable())
                ? Integer.valueOf(overtime.save(b.nightOvertimeTable(), "N"))
                : c.nightOvertimeTableId(); // boxed: a null id must not unbox (NPE)
        if (day == null || day == 0)
            throw invalid("Informe a Tabela de Hora Extra diurna (aba Tabela de HE).", "dayOvertimeTable");
        return new ParametersDAO.CalculationValues(
                calc.freeDayBreakTracking(),
                calc.preCalculationFm(),
                calc.fullBreakPayment(),
                calc.automaticBreak(),
                calc.nightPremiumOnOvertime(),
                calc.nightPremiumDeductsBreak(),
                calc.nightPremiumUntilWorkdayEnd(),
                calc.nightPremiumToleranceAtEnds(),
                calc.workedWeeklyRest(),
                calc.rest11h(),
                calc.rest35h(),
                calc.cltBreakDeductionAbove(),
                calc.freeDayMinimum(),
                calc.freeDayBreakAboveA(),
                calc.freeDayBreakDeductA(),
                calc.freeDayBreakAboveB(),
                calc.freeDayBreakDeductB(),
                calc.nightPremiumStart(),
                calc.nightPremiumEnd(),
                calc.nightPremiumTolerance(),
                calc.overtimeEntryDay(),
                calc.overtimePunchDay(),
                calc.overtimeWholeFreeDay(),
                calc.breakDeductionType(),
                calc.workdayEndLimitHour(),
                calc.rest35hCondition(),
                day,
                night); // 0 stays 0, as the legacy wrote it
    }

    /** the hour bank rules, rewritten from zero (credits C, debits D); an empty line is skipped */
    private void saveRules(int id, ParameterHourBankDTO h) {
        parameters.deleteRules(id);
        saveRules(id, h.credits(), "C", "Crédito");
        saveRules(id, h.debits(), "D", "Débito");
    }

    private void saveRules(int id, List<HourBankRuleDTO> rules, String type, String caption) {
        int order = 0;
        for (HourBankRuleDTO r : rules == null ? List.<HourBankRuleDTO>of() : rules) {
            if (r == null) continue;
            Integer o = eventId(r.origin());
            Integer d = eventId(r.destination());
            Integer x = eventId(r.excess());
            if (o == null && d == null && x == null) continue;
            if (o == null || d == null || x == null)
                throw invalid("Banco de horas (" + caption + ", linha " + (order + 1)
                        + "): informe origem, destino e excedente.");
            overtime.checkEvent(o, "Banco de horas (" + caption + ") – origem");
            overtime.checkEvent(d, "Banco de horas (" + caption + ") – destino");
            overtime.checkEvent(x, "Banco de horas (" + caption + ") – excedente");
            BigDecimal pct = percentage(r.percentage(), "percentual da regra");
            parameters.insertRule(
                    id,
                    order,
                    new ParametersDAO.RuleRow(
                            type,
                            o,
                            pct == null ? BigDecimal.ZERO : pct,
                            d,
                            x,
                            Boolean.TRUE.equals(r.showPercentage())));
            order++;
        }
    }

    private static Integer eventId(EventRefDTO e) {
        return e == null || e.eventId() == null || e.eventId() == 0 ? null : e.eventId();
    }
}

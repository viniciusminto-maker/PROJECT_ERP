package com.projecterp.ponto.services.registrations;

import static com.projecterp.ponto.services.registrations.RegistrationRules.invalid;

import com.projecterp.ponto.dao.registrations.OvertimeTablesDAO;
import com.projecterp.ponto.dao.registrations.ParametersDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dtos.registrations.EventRefDTO;
import com.projecterp.ponto.dtos.registrations.HourBankRuleDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeBandDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeDayDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableDTO;
import com.projecterp.ponto.dtos.registrations.ParameterCalculationsDTO;
import com.projecterp.ponto.dtos.registrations.ParameterDTO;
import com.projecterp.ponto.dtos.registrations.ParameterHourBankDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveResultDTO;
import com.projecterp.ponto.dtos.registrations.SimplePercentagesDTO;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The parameter wizard (Registrations -> Parameters, simple mode): the mode (hour bank, overtime or monthly
 * compensation) is read from the event each day generates in the day overtime table; saving changes only the first band
 * of each day, the hour bank rules and the transfers, on a copy of an existing parameter of the same mode when it is a
 * new one (a parameter has many required rules). A missing "HORA EXTRA X%" event is created by copying an overtime
 * event; an overtime table shared with other parameters gets an own copy.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SimpleParameterService {
    static final String BANK = "bank";
    static final String OVERTIME = "overtime";
    static final String COMPENSATION = "compensation";
    static final String OTHER = "other";

    /** overtime percentages accepted by the wizard (the CLT asks at least 50%) */
    static final double MIN_PERCENTAGE = 50;

    static final double MAX_PERCENTAGE = 300;

    /** the band of the wizard goes up to 99:59 */
    static final String WHOLE_DAY = "99:59";

    /** week entries of the day overtime table */
    static final int SUNDAY = 0;

    static final int SATURDAY = 6;
    static final int HOLIDAY = 7;
    static final int DAY_OFF = 8;

    private final ParametersDAO parameters;
    private final RegistrationEventsDAO events;
    private final RegistrationLookupsDAO lookups;
    private final OvertimeTablesDAO tables;
    private final ParametersService parametersService;

    /** an active event with its factor (0 when empty) */
    record BaseEvent(Integer id, Integer code, String description, double factor) {}

    /** the events the wizard looks for by name, found once per request */
    static final class Base {
        final List<BaseEvent> list;
        BaseEvent hoursCredit;
        BaseEvent hoursCredit100;
        BaseEvent compCredit;
        BaseEvent compCreditMeal;
        BaseEvent hoursDebit;
        BaseEvent compDebit;
        BaseEvent compAbsence;
        BaseEvent compDebitMeal;
        BaseEvent lateness;
        final List<BaseEvent> bankDebits = new ArrayList<>();

        Base(List<BaseEvent> list) {
            this.list = list;
        }

        BaseEvent lookup(String regex, String not) {
            for (BaseEvent e : list)
                if (matches(regex, e.description()) && !(not != null && matches(not, e.description()))) return e;
            return null;
        }

        static BaseEvent orElse(BaseEvent a, BaseEvent b) {
            return a != null ? a : b;
        }
    }

    static boolean matches(String regex, String text) {
        return Pattern.compile(regex).matcher(RegistrationRules.normalize(text)).find();
    }

    /** the wizard's view: the parameter, its active employees and the mode read from the day overtime table */
    @Transactional(readOnly = true)
    public SimpleParameterDTO get(int id) {
        ParametersDAO.ParameterRow row = parameters.find(id);
        if (row == null) throw new NotFoundException("Parâmetro não encontrado.");
        ParameterDTO p = parametersService.toDTO(row);
        int people = lookups.countActiveEmployees(RegistrationType.PARAMETER, id);
        Reading r = read(p, base());
        return new SimpleParameterDTO(
                p.id(),
                p.code(),
                p.description(),
                people,
                r.mode(),
                r.currentDescription(),
                r.percentages(),
                r.weeklyRestBank(),
                r.weeklyRestCompensation());
    }

    /** saves by the wizard (id) or creates a new parameter from a model of the same mode (id 0) */
    @Transactional
    public SimpleParameterSaveResultDTO save(SimpleParameterSaveDTO body, int id, CredentialsDTO who) {
        int origin = id != 0 ? id : model(body.mode());
        ParametersDAO.ParameterRow row = parameters.find(origin);
        if (row == null) throw new NotFoundException("Parâmetro não encontrado.");
        ParameterDTO p = parametersService.toDTO(row);
        p = named(p, body, id);
        p = apply(p, body);
        p = ownTable(p, id);
        int newId = parametersService.save(withTableIds(p), id);
        log.info("Parameter {} saved by the wizard by {}", newId, who.login());
        return new SimpleParameterSaveResultDTO(
                newId,
                p.code(),
                id != 0
                        ? "Parâmetro atualizado. Recalcule os períodos abertos para aplicar as novas regras."
                        : "Parâmetro criado.");
    }

    /* ---------------- steps ---------------- */

    Base base() {
        List<BaseEvent> list = new ArrayList<>();
        for (RegistrationEventsDAO.EventRow e : events.events(true))
            list.add(new BaseEvent(
                    e.id(),
                    e.code(),
                    e.description(),
                    e.factor() == null ? 0 : e.factor().doubleValue()));
        list.sort(Comparator.comparing(BaseEvent::id));
        Base b = new Base(list);
        b.hoursCredit = Base.orElse(b.lookup("^CREDITO HORAS\\z", null), b.lookup("CREDITO HORAS", "100|REFEI"));
        b.hoursCredit100 = b.lookup("CREDITO HORAS 100", null);
        b.compCredit =
                Base.orElse(b.lookup("^CREDITO COMPENSACAO\\z", null), b.lookup("CREDITO COMPENSACAO", "100|REFEI"));
        b.compCreditMeal = b.lookup("CREDITO COMP.* REFEI", null);
        b.hoursDebit = Base.orElse(b.lookup("^DEBITO HORAS\\z", null), b.lookup("DEBITO HORAS", null));
        b.compDebit = Base.orElse(b.lookup("^DEBITO COMPENSACAO\\z", null), b.lookup("DEBITO COMPENSACAO", null));
        b.compAbsence = b.lookup("FALTA COMPENSACAO", null);
        b.compDebitMeal = b.lookup("DEBITO COMP.* REFEI", null);
        b.lateness = Base.orElse(b.lookup("^ATRASOS\\z", null), b.lookup("ATRASO", "BANCO|REFEI"));
        for (String n : List.of(
                "ATRASOS BANCO",
                "ATRASOS REFEICAO BANCO",
                "FALTAS BANCO",
                "SAIDA ANTECIPADA BANCO",
                "PAGAMENTO HORAS BANCO"))
            for (BaseEvent e : list)
                if (RegistrationRules.normalize(e.description()).equals(n)) {
                    b.bankDebits.add(e);
                    break;
                }
        return b;
    }

    static boolean isOvertime(BaseEvent e) {
        return matches("^HORA EXTRA \\d", e.description()) && !matches("NOTURN|REFEI|CASCATA", e.description());
    }

    /**
     * the parameter a new one copies: the first active one of the same mode, the first active one or, with none active
     * (every one deleted), the first deleted one: a new parameter can always be created while the base has any
     * (a new base is born with the standard ones, db/base V50)
     */
    int model(String mode) {
        List<ParametersDAO.ParameterRow> all = parameters.active();
        if (all.isEmpty()) {
            ParametersDAO.ParameterRow any = parameters.first();
            if (any == null)
                throw invalid(
                        "Esta base não tem nenhum parâmetro para servir de modelo (base sem a configuração padrão)."
                                + " Avise o suporte.");
            return any.id();
        }
        Base base = base();
        for (ParametersDAO.ParameterRow row : all)
            if (read(parametersService.toDTO(row), base).mode().equals(mode)) return row.id();
        return all.get(0).id();
    }

    /** a new parameter: code (empty = next) and name; an existing one: the name when sent */
    private ParameterDTO named(ParameterDTO p, SimpleParameterSaveDTO b, int id) {
        String typed = b.description() == null ? "" : b.description().trim();
        if (typed.length() > 100) typed = typed.substring(0, 100);
        Integer code = p.code();
        String description = p.description();
        if (id == 0) {
            code = b.code() != null && b.code() != 0 ? b.code() : parameters.nextCode();
            description = typed;
            if (description.isEmpty()) throw invalid("Informe o nome do parâmetro.");
        } else if (!typed.isEmpty()) description = typed;
        return new ParameterDTO(
                p.id(),
                code,
                description,
                p.events(),
                p.calculations(),
                p.monthly(),
                p.hourBank(),
                p.dayOvertimeTable(),
                p.nightOvertimeTable());
    }

    /** the mode read from the first band of each day of the day overtime table */
    record Reading(
            String mode,
            String currentDescription,
            SimplePercentagesDTO percentages,
            String weeklyRestBank,
            String weeklyRestCompensation) {}

    static OvertimeBandDTO firstBand(ParameterDTO p, int index) {
        OvertimeTableDTO t = p.dayOvertimeTable();
        if (t == null || t.week() == null || index >= t.week().size()) return null;
        OvertimeDayDTO d = t.week().get(index);
        if (d == null || d.overtime() == null || d.overtime().isEmpty()) return null;
        return d.overtime().get(0);
    }

    static Reading read(ParameterDTO p, Base base) {
        OvertimeBandDTO weekday = firstBand(p, 1);
        OvertimeBandDTO sunday = firstBand(p, SUNDAY);
        OvertimeBandDTO saturday = firstBand(p, SATURDAY);
        String mode = OTHER;
        String desc = weekday == null ? null : weekday.description();
        if (matches("CREDITO HORAS", desc)) mode = BANK;
        else if (matches("COMPENSA", desc)) mode = COMPENSATION;
        else if (weekday != null && factorOf(base, weekday) > 1) mode = OVERTIME;
        String ps = percentageOf(base, weekday);
        String pb = percentageOf(base, saturday);
        String pd = percentageOf(base, sunday);
        String sundayDesc = sunday == null ? null : sunday.description();
        String bank = "overtime100";
        if (matches("CREDITO HORAS 100", sundayDesc)) bank = "bank100";
        else if (matches("CREDITO HORAS", sundayDesc)) bank = "bank";
        String compensation = matches("COMPENSA", sundayDesc) ? "compensation" : "pay100";
        return new Reading(
                mode,
                desc,
                new SimplePercentagesDTO(
                        ps.isEmpty() ? "50" : ps,
                        !pb.isEmpty() ? pb : !ps.isEmpty() ? ps : "60",
                        pd.isEmpty() ? "100" : pd),
                bank,
                compensation);
    }

    private static double factorOf(Base base, OvertimeBandDTO band) {
        for (BaseEvent e : base.list) if (e.id().equals(band.eventId())) return e.factor();
        return 0;
    }

    /** "50" for an event of factor 1.5; "" when it is not an overtime event */
    private static String percentageOf(Base base, OvertimeBandDTO band) {
        if (band == null || band.eventId() == null) return "";
        double f = factorOf(base, band);
        return f > 1 ? String.valueOf(Math.round((f - 1) * 100)) : "";
    }

    /** the event "HORA EXTRA X%": the one with this factor or a copy of an overtime event */
    BaseEvent overtimeEvent(Base base, double pct) {
        double factor = Math.round((1 + pct / 100) * 100) / 100.0;
        for (BaseEvent e : base.list) if (isOvertime(e) && Math.abs(e.factor() - factor) < 0.001) return e;
        BaseEvent model = null;
        for (BaseEvent e : base.list)
            if (isOvertime(e)) {
                model = e;
                break;
            }
        if (model == null)
            throw invalid(
                    "Não há nenhum evento de hora extra para servir de modelo. Cadastre um em Cadastros › Eventos.");
        int code = events.nextCode();
        String description = "HORA EXTRA " + (long) pct + "%";
        int id = events.copyEvent(model.id(), description, code, BigDecimal.valueOf(factor));
        // same nature (positive/overtime) and summaries as the model
        events.copyNatures(model.id(), id);
        events.copySummaries(model.id(), id);
        BaseEvent e = new BaseEvent(id, code, description, factor);
        base.list.add(e);
        return e;
    }

    private static BaseEvent required(BaseEvent e, String name) {
        if (e == null)
            throw invalid("Não encontrei o evento \"" + name
                    + "\" no cadastro de eventos. Cadastre-o (ou use as configurações avançadas).");
        return e;
    }

    private static BaseEvent overtime60(Base base) {
        for (BaseEvent e : base.list) if (isOvertime(e) && e.factor() > 1 && e.factor() < 2) return e;
        for (BaseEvent e : base.list) if (isOvertime(e)) return e;
        return null;
    }

    private static EventRefDTO ref(BaseEvent e) {
        return e == null ? null : EventRefDTO.of(e.id(), e.code(), e.description());
    }

    private static HourBankRuleDTO rule(BaseEvent o, double pct, BaseEvent d, BaseEvent x, boolean show) {
        return new HourBankRuleDTO(null, ref(o), BigDecimal.valueOf(pct), ref(d), ref(x), show);
    }

    private static double percentage(BigDecimal v) {
        if (v == null || v.doubleValue() < MIN_PERCENTAGE || v.doubleValue() > MAX_PERCENTAGE)
            throw invalid("Informe percentuais de hora extra entre 50% e 300% (a CLT exige no mínimo 50%).");
        return Math.round(v.doubleValue());
    }

    /** what each mode changes: the first band of each day, the hour bank rules and the transfers */
    ParameterDTO apply(ParameterDTO p, SimpleParameterSaveDTO s) {
        Base base = base();
        String mode = s.mode();
        if (!BANK.equals(mode) && !OVERTIME.equals(mode) && !COMPENSATION.equals(mode))
            throw invalid("Escolha a modalidade: banco de horas, hora extra ou compensação mensal.");
        Map<Integer, BaseEvent> day = new HashMap<>();
        List<HourBankRuleDTO> credits = new ArrayList<>();
        List<HourBankRuleDTO> debits = new ArrayList<>();
        boolean transfer;
        if (OVERTIME.equals(mode)) {
            var pcts = s.percentages();
            BaseEvent week = overtimeEvent(base, percentage(pcts == null ? null : pcts.weekdays()));
            BaseEvent sat = overtimeEvent(base, percentage(pcts == null ? null : pcts.saturday()));
            BaseEvent sun = overtimeEvent(base, percentage(pcts == null ? null : pcts.sunday()));
            for (int d = 1; d <= 5; d++) day.put(d, week);
            day.put(SATURDAY, sat);
            restDays(day, sun);
            transfer = false;
        } else if (BANK.equals(mode)) {
            BaseEvent ch = required(base.hoursCredit, "CREDITO HORAS");
            BaseEvent he60 = overtime60(base);
            for (int d = 1; d <= SATURDAY; d++) day.put(d, ch);
            String dsrBank = s.weeklyRestBank();
            BaseEvent dsr = "bank100".equals(dsrBank)
                    ? required(base.hoursCredit100, "CREDITO HORAS 100%")
                    : "bank".equals(dsrBank) ? ch : overtimeEvent(base, 100);
            restDays(day, dsr);
            credits.add(rule(ch, 0, ch, he60 != null ? he60 : ch, false));
            if ("bank100".equals(dsrBank)) credits.add(rule(dsr, 2, dsr, overtimeEvent(base, 100), true));
            if (base.hoursDebit != null && base.lateness != null) {
                List<BaseEvent> l = new ArrayList<>();
                l.add(base.hoursDebit);
                l.addAll(base.bankDebits);
                for (BaseEvent e : l) debits.add(rule(e, 0, base.hoursDebit, base.lateness, false));
            }
            transfer = true;
        } else {
            BaseEvent cc = required(base.compCredit, "CREDITO COMPENSAÇÃO");
            BaseEvent he60 = overtime60(base);
            for (int d = 1; d <= SATURDAY; d++) day.put(d, cc);
            restDays(day, "compensation".equals(s.weeklyRestCompensation()) ? cc : overtimeEvent(base, 100));
            credits.add(rule(cc, 0, he60, he60, false));
            if (base.compCreditMeal != null) credits.add(rule(base.compCreditMeal, 0, he60, he60, false));
            if (base.lateness != null)
                for (BaseEvent e : new BaseEvent[] {base.compDebit, base.compAbsence, base.compDebitMeal})
                    if (e != null) debits.add(rule(e, 0, base.lateness, base.lateness, false));
            transfer = false;
        }
        return new ParameterDTO(
                p.id(),
                p.code(),
                p.description(),
                p.events(),
                p.calculations(),
                p.monthly(),
                hourBank(p.hourBank(), transfer, credits, debits),
                dayTable(p.dayOvertimeTable(), day),
                p.nightOvertimeTable());
    }

    /** Sunday, holiday and day off */
    private static void restDays(Map<Integer, BaseEvent> day, BaseEvent e) {
        day.put(SUNDAY, e);
        day.put(HOLIDAY, e);
        day.put(DAY_OFF, e);
    }

    private static ParameterHourBankDTO hourBank(
            ParameterHourBankDTO h, boolean transfer, List<HourBankRuleDTO> credits, List<HourBankRuleDTO> debits) {
        return new ParameterHourBankDTO(
                transfer,
                transfer,
                h.creditPercentage(),
                h.debitPercentage(),
                h.creditLimit(),
                h.debitLimit(),
                h.tolerance(),
                h.customization(),
                h.cycleStart(),
                h.creditValidity(),
                h.creditValidityType(),
                h.debitValidity(),
                h.debitValidityType(),
                h.accountingType(),
                credits,
                debits);
    }

    /** only the first band of each day changes (the other bands, standby, meal and art. 71 stay) */
    private static OvertimeTableDTO dayTable(OvertimeTableDTO t0, Map<Integer, BaseEvent> day) {
        OvertimeTableDTO t =
                t0 != null ? t0 : new OvertimeTableDTO(null, null, "", null, null, null, null, null, List.of());
        List<OvertimeDayDTO> current = t.week() == null ? List.of() : t.week();
        List<OvertimeDayDTO> week = new ArrayList<>();
        for (int s = 0; s < OvertimeTablesService.WEEK.size(); s++) {
            OvertimeDayDTO c = null;
            for (OvertimeDayDTO x : current)
                if (x != null && Integer.valueOf(s).equals(x.weekday())) {
                    c = x;
                    break;
                }
            if (c == null) c = new OvertimeDayDTO(s, OvertimeTablesService.WEEK.get(s), bands(null), null, null, null);
            BaseEvent e = day.get(s);
            if (e == null) {
                week.add(c);
                continue;
            }
            OvertimeBandDTO f = new OvertimeBandDTO(e.id(), e.code(), e.description(), null, WHOLE_DAY);
            week.add(new OvertimeDayDTO(c.weekday(), c.name(), bands(f), c.standby(), c.meal(), c.art71()));
        }
        return new OvertimeTableDTO(
                t.id(),
                t.code(),
                t.description(),
                t.type(),
                t.distinguishesRest(),
                t.distinguishesCompensated(),
                t.concatenatesNight(),
                t.distinguishesMealStandby(),
                week);
    }

    private static List<OvertimeBandDTO> bands(OvertimeBandDTO first) {
        List<OvertimeBandDTO> l = new ArrayList<>();
        l.add(first);
        l.add(null);
        l.add(null);
        l.add(null);
        return l;
    }

    /** a day overtime table shared with other parameters: the wizard creates an own one */
    private ParameterDTO ownTable(ParameterDTO p, int id) {
        OvertimeTableDTO t = p.dayOvertimeTable();
        Integer tableId = t.id() == null || t.id() == 0 ? null : t.id();
        if (tableId != null && parameters.countOthersUsingDayTable(tableId, id) == 0) return p;
        String description = "CD_PAR: " + p.code() + " | " + p.description();
        if (description.length() > 100) description = description.substring(0, 100);
        OvertimeTableDTO own = new OvertimeTableDTO(
                null,
                tables.nextCode(),
                description,
                t.type(),
                t.distinguishesRest(),
                t.distinguishesCompensated(),
                t.concatenatesNight(),
                t.distinguishesMealStandby(),
                t.week());
        return new ParameterDTO(
                p.id(),
                p.code(),
                p.description(),
                p.events(),
                p.calculations(),
                p.monthly(),
                p.hourBank(),
                own,
                p.nightOvertimeTable());
    }

    /** the parameter to save: the day table goes saved with it; the night one stays as it is (only its id) */
    private static ParameterSaveDTO withTableIds(ParameterDTO p) {
        ParameterCalculationsDTO c = p.calculations();
        Integer night = p.nightOvertimeTable() != null && p.nightOvertimeTable().id() != null
                ? p.nightOvertimeTable().id()
                : c.nightOvertimeTableId();
        ParameterCalculationsDTO calc = new ParameterCalculationsDTO(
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
                c.cltBreakDeductionAbove(),
                c.freeDayMinimum(),
                c.freeDayBreakAboveA(),
                c.freeDayBreakDeductA(),
                c.freeDayBreakAboveB(),
                c.freeDayBreakDeductB(),
                c.nightPremiumStart(),
                c.nightPremiumEnd(),
                c.nightPremiumTolerance(),
                c.overtimeType(),
                c.nightPremiumBreakDeductionType(),
                c.nightPremiumWorkdayEndLimitHour(),
                c.rest35hCondition(),
                p.dayOvertimeTable().id(),
                night);
        return new ParameterSaveDTO(
                p.code(), p.description(), p.events(), calc, p.monthly(), p.hourBank(), p.dayOvertimeTable(), null);
    }
}

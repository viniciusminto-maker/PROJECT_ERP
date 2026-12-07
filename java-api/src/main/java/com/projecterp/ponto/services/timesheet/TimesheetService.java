package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO.AlignCleanup;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.timesheet.GridDAO.EmployeeRow;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.DayControl;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.PunchInfo;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.StandbyPeriod;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.StandbyRange;
import com.projecterp.ponto.dtos.timesheet.AllowanceDTO;
import com.projecterp.ponto.dtos.timesheet.ApproveSuggestionsDTO;
import com.projecterp.ponto.dtos.timesheet.CalculateDTO;
import com.projecterp.ponto.dtos.timesheet.DaysChangeDTO;
import com.projecterp.ponto.dtos.timesheet.IncludeBatchDTO;
import com.projecterp.ponto.dtos.timesheet.IncludePunchesDTO;
import com.projecterp.ponto.dtos.timesheet.PostingDTO;
import com.projecterp.ponto.dtos.timesheet.PunchHourDTO;
import com.projecterp.ponto.dtos.timesheet.RestoreDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyCreateDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyDeleteDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyPeriodDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetEmployeeDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetOptionsDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO.Recalculation;
import com.projecterp.ponto.enums.DayActivity;
import com.projecterp.ponto.enums.PunchAction;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.enums.TimesheetDayField;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Timesheet maintenance (Timesheet screen): including punches, disregard/restore/delete, batch changes, allowance
 * (calculo_002), manual posting (calculo_011), on call, calculate/restore and approving the suggestions. The SAME
 * database routines with the same arguments as before; every write runs in one transaction (@Transactional) and the
 * approval of a solicitation joins its transaction. Company scope of the employee (and of the punch) via CompanyScopeService.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TimesheetService {
    /** most days a batch of the timesheet changes at once */
    public static final int MAX_DAYS = PeriodRules.MAX_GRID_DAYS;

    static final Pattern RE_TIME = Pattern.compile("^([01]\\d|2[0-3]):([0-5]\\d)\\z");
    private static final Pattern RE_ALLOWANCE_HOURS = Pattern.compile("^(\\d{1,2}):([0-5]\\d)\\z");
    private static final Pattern RE_POSTING_HOURS = Pattern.compile("^(\\d{1,3}):([0-5]\\d)\\z");
    private static final DateTimeFormatter STANDBY_OUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter STANDBY_OVERLAP = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter RESTORE_LOG = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public static final String CHOOSE_EMPLOYEE = "Escolha um colaborador.";
    static final String ENGINE_PENDING_WARNING =
            "Alteração gravada. O cálculo automático será liberado quando a migração do motor de cálculo terminar; até lá os eventos do dia não são atualizados.";
    static final String ROUTINE_ALLOWANCE = "calculo_002";
    static final String ROUTINE_PUNCH = "calculo_005";
    static final String ROUTINE_POSTING = "calculo_011";
    static final String ROUTINE_SCHEDULE = "calculo_012";

    private final TimesheetDAO timesheet;
    private final GridService grid;
    private final CalculationRoutinesDAO engine;
    private final CompanyScopeService scope;
    private final AuditDAO audit;

    /* ------------------------------------------------------------------ lists */

    @Transactional(readOnly = true)
    public List<TimesheetEmployeeDTO> employees(
            boolean dismissed, Integer companyId, String search, CredentialsDTO who) {
        return timesheet.employees(dismissed, companyId, search == null ? "" : search.trim(), who.companyIds());
    }

    @Transactional(readOnly = true)
    public TimesheetOptionsDTO options() {
        return new TimesheetOptionsDTO(
                timesheet.scheduleOptions(),
                timesheet.parameterOptions(),
                timesheet.eventOptions(),
                timesheet.justificationOptions(),
                timesheet.punchReasonOptions(),
                DayActivity.labels(),
                new TimesheetOptionsDTO.Engine(
                        engine.engineAvailable(),
                        engine.routineExists(ROUTINE_ALLOWANCE),
                        engine.routineExists(ROUTINE_POSTING)));
    }

    /* ------------------------------------------------------------------ including punches */

    /** punches on one day (the reason is optional here) */
    @Transactional
    public TimesheetResultDTO includePunches(IncludePunchesDTO b, CredentialsDTO who) {
        if (b.employeeId() == null || b.employeeId() == 0 || b.date() == null)
            throw new BusinessException("Informe colaborador e data.");
        scope.checkPerson(who, b.employeeId());
        List<PunchHourDTO> hours = filledHours(b.hours());
        if (hours.isEmpty()) throw new BusinessException("Digite pelo menos uma hora (ex.: 08:00).");
        includeHours(b.employeeId(), b.date(), hours, b.justificationId());
        return recalculate(b.employeeId(), b.date(), b.date()).with(hours.size() + " batida(s) incluída(s).");
    }

    /*
     * Punches on several days, with the reason (Portaria 671: a manual inclusion needs one). All or nothing. Runs in
     * the caller's transaction: the route and the approval of a solicitation.
     */
    @Transactional
    public TimesheetResultDTO includeBatch(IncludeBatchDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), "Informe o colaborador.", who);
        if (b.justificationId() == null) throw new BusinessException("Escolha a justificativa da inclusão.");
        List<IncludeBatchDTO.Day> days = batchDays(b.days());
        if (!timesheet.punchReasonExists(b.justificationId()))
            throw new BusinessException("Justificativa não encontrada.");
        int total = 0;
        for (IncludeBatchDTO.Day d : days) {
            List<PunchHourDTO> hours = filledHours(d.hours());
            includeHoursOfDay(employee, d.date(), hours, b.justificationId());
            total += hours.size();
        }
        LocalDate first = days.get(0).date();
        LocalDate last = days.get(days.size() - 1).date();
        return recalculate(employee, first, last).with(total + " batida(s) incluída(s) em " + days.size() + " dia(s).");
    }

    /** the days with at least one hour, checked and sorted */
    private static List<IncludeBatchDTO.Day> batchDays(List<IncludeBatchDTO.Day> input) {
        List<IncludeBatchDTO.Day> days = new ArrayList<>();
        for (IncludeBatchDTO.Day d : input == null ? List.<IncludeBatchDTO.Day>of() : input) {
            if (d == null || d.date() == null) throw new BusinessException("Data inválida: ");
            if (!filledHours(d.hours()).isEmpty()) days.add(d);
        }
        if (days.isEmpty()) throw new BusinessException("Digite pelo menos uma hora (ex.: 08:00) em algum dia.");
        if (days.size() > MAX_DAYS) throw new BusinessException("Inclua no máximo 62 dias por vez.");
        days.sort((x, y) -> x.date().compareTo(y.date()));
        return days;
    }

    /** a day of the batch: the error message starts with the day (dd/mm/yyyy) */
    private void includeHoursOfDay(int employee, LocalDate day, List<PunchHourDTO> hours, Integer reason) {
        try {
            includeHours(employee, day, hours, reason);
        } catch (BusinessException e) {
            throw new BusinessException(DateUtils.br(day) + ": " + e.getMessage());
        }
    }

    /** includes the punches of a day with the reason (fk_just_01310; null = none) */
    void includeHours(int employee, LocalDate day, List<PunchHourDTO> hours, Integer reason) {
        ensureControl(employee, day);
        DayControl ctl = timesheet.controlDay(employee, day);
        boolean original = engine.routineExists(ROUTINE_PUNCH);
        for (PunchHourDTO h : hours) {
            String raw = h.time() == null ? "" : h.time();
            Matcher m = RE_TIME.matcher(raw.trim());
            if (!m.find()) throw new BusinessException("Hora inválida: \"" + raw + "\". Use HH:MM, por exemplo 08:00.");
            int offset = offset(h.dayOffset());
            String time = m.group(1) + ":" + m.group(2);
            LocalDateTime at = at(day, offset, m);
            if (timesheet.punchExists(employee, at))
                throw new BusinessException("Já existe uma batida às " + time + " nesse dia.");
            if (original) {
                timesheet.callIncludePunch(
                        employee,
                        day,
                        minutes(m),
                        includedType(offset),
                        ctl == null ? null : ctl.schedule(),
                        TimesheetDAO.activityOf(ctl));
                // the original routine does not take the reason: it goes on the punch it has just included
                if (reason != null) timesheet.setIncludedPunchReason(employee, at, reason);
            } else {
                timesheet.insertPunch(employee, day, at, ctl, reason, TimesheetDAO.SERIES_WEB);
                timesheet.deleteMissingMarks(employee, day);
            }
        }
    }

    /* ------------------------------------------------------------------ one punch */

    /** disregard (O -> D), restore (D -> O) or delete (included punches only) */
    @Transactional
    public TimesheetResultDTO changePunch(long punchId, String action, Integer reason, CredentialsDTO who) {
        return changePunch(punchId, PunchAction.fromPath(action), reason, who);
    }

    @Transactional
    public TimesheetResultDTO changePunch(long punchId, PunchAction action, Integer reason, CredentialsDTO who) {
        scope.checkPunch(who, punchId);
        PunchInfo p = timesheet.punch(punchId);
        if (p == null) throw new NotFoundException("Batida não encontrada. Atualize a tela.");
        String type = PunchType.VALID.contains(punchTypeOf(p.type()))
                        && !PunchType.ORIGINAL.value().equals(p.type())
                ? PunchType.INCLUDED.value()
                : p.type();
        DayControl ctl = scheduleOfPunch(p);
        switch (action) {
            case DISREGARD -> disregard(p, type, ctl, reason);
            case RESTORE -> restore(p, type, who);
            case DELETE -> delete(p, type, ctl);
        }
        return recalculate(p.employeeId(), p.day(), p.day()).with(action.doneMessage());
    }

    private DayControl scheduleOfPunch(PunchInfo p) {
        DayControl ctl = timesheet.controlDay(p.employeeId(), p.day());
        if (ctl == null) ctl = timesheet.punchSchedule(p.id());
        return ctl;
    }

    private void disregard(PunchInfo p, String type, DayControl ctl, Integer reason) {
        if (PunchType.INCLUDED.value().equals(type))
            throw new BusinessException("Batida incluída manualmente: use \"Excluir\" em vez de desconsiderar.");
        if (!PunchType.ORIGINAL.value().equals(type))
            throw new BusinessException("Só batidas do relógio podem ser desconsideradas.");
        if (engine.routineExists(ROUTINE_PUNCH))
            timesheet.callChangePunch(
                    p.employeeId(),
                    p.dateTime(),
                    PunchType.DISREGARDED.value(),
                    ctl == null ? null : ctl.schedule(),
                    TimesheetDAO.activityOf(ctl),
                    p.id());
        else timesheet.setPunchType(p.id(), PunchType.DISREGARDED);
        // the reason of the correction stays on the disregarded original punch
        if (reason != null) timesheet.setPunchReason(p.id(), reason);
    }

    private void restore(PunchInfo p, String type, CredentialsDTO who) {
        if (!PunchType.DISREGARDED.value().equals(type))
            throw new BusinessException("Essa batida não está desconsiderada.");
        timesheet.setPunchType(p.id(), PunchType.ORIGINAL);
        String name = timesheet.employeeName(p.employeeId());
        if (name != null)
            audit.log(
                    who,
                    "U",
                    "HS_TB_01310",
                    "RESTAURANDO REGISTRO ( " + name + " ) - MARCACAO( " + RESTORE_LOG.format(p.dateTime()) + " )");
    }

    /** the calculo_005 type that deletes an included punch */
    private static final String DELETE_TYPE = "E";

    private void delete(PunchInfo p, String type, DayControl ctl) {
        if (PunchType.ORIGINAL.value().equals(type)
                || PunchType.DISREGARDED.value().equals(type))
            throw new BusinessException(
                    "Batidas do relógio não podem ser excluídas (exigência da Portaria 671). Use \"Desconsiderar\".");
        if (engine.routineExists(ROUTINE_PUNCH) && PunchType.INCLUDED.value().equals(type))
            timesheet.callChangePunch(
                    p.employeeId(),
                    p.dateTime(),
                    DELETE_TYPE,
                    ctl == null ? null : ctl.schedule(),
                    TimesheetDAO.activityOf(ctl),
                    p.id());
        else timesheet.deletePunch(p.id());
    }

    /* ------------------------------------------------------------------ batch changes */

    /** activity, schedule (code) or parameter (id) on the dates */
    @Transactional
    public TimesheetResultDTO changeDays(String field, DaysChangeDTO b, CredentialsDTO who) {
        return changeDays(TimesheetDayField.fromPath(field), b, who);
    }

    @Transactional
    public TimesheetResultDTO changeDays(TimesheetDayField field, DaysChangeDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<LocalDate> dates = dateList(b.dates());
        int value = validDayValue(field, b.value());
        boolean via012 = field == TimesheetDayField.SCHEDULE && engine.routineExists(ROUTINE_SCHEDULE);
        Integer schedulePk = field == TimesheetDayField.SCHEDULE ? timesheet.schedulePkByCode(value) : null;
        for (LocalDate d : dates) {
            ensureControl(employee, d);
            if (field != TimesheetDayField.PARAMETER)
                timesheet.saveDay(field, employee, d, field == TimesheetDayField.ACTIVITY ? value : schedulePk);
            if (via012) timesheet.callChangeSchedule(employee, d, schedulePk);
            else timesheet.updateDayPunches(field, value, employee, d);
        }
        return recalculate(employee, dates.get(0), dates.get(dates.size() - 1))
                .with(field.label() + " alterado em " + dates.size() + " dia(s).");
    }

    private int validDayValue(TimesheetDayField field, Integer value) {
        switch (field) {
            case ACTIVITY -> {
                if (DayActivity.of(value) == null) throw new BusinessException("Escolha a atividade.");
            }
            case SCHEDULE -> {
                if (value == null || !timesheet.scheduleExists(value))
                    throw new BusinessException("Escolha um horário válido.");
            }
            case PARAMETER -> {
                if (value == null || !timesheet.parameterExists(value))
                    throw new BusinessException("Escolha um parâmetro válido.");
            }
        }
        return value;
    }

    /* ------------------------------------------------------------------ allowance and manual posting */

    /** allowance (calculo_002) on the dates; runs in the caller's transaction (route or approval) */
    @Transactional
    public TimesheetResultDTO applyAllowance(AllowanceDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<LocalDate> dates = dateList(b.dates());
        if (b.sourceEventId() == null || b.sourceEventId() == 0)
            throw new BusinessException("Escolha o evento a abonar (ex.: Faltas, Atrasos).");
        if (b.targetEventId() == null || b.targetEventId() == 0)
            throw new BusinessException("Escolha o evento de abono (para onde vão as horas abonadas).");
        Integer minutes = Boolean.TRUE.equals(b.wholeDay()) ? null : allowanceMinutes(b.hours());
        if (!engine.routineExists(ROUTINE_ALLOWANCE))
            throw new BusinessException("A rotina de abono ainda está em migração.");
        for (LocalDate d : dates)
            timesheet.callAllowance(
                    employee,
                    d,
                    b.sourceEventId(),
                    b.targetEventId(),
                    b.justificationId() == null ? 0 : b.justificationId(),
                    minutes == null ? 0 : minutes,
                    minutes == null ? "T" : "P");
        return Recalculation.DONE.with("Abono lançado em " + dates.size() + " dia(s).");
    }

    private static int allowanceMinutes(String hours) {
        Matcher m = RE_ALLOWANCE_HOURS.matcher(hours == null ? "" : hours.trim());
        if (!m.find())
            throw new BusinessException("Informe as horas a abonar (HH:MM) ou marque \"abonar o dia inteiro\".");
        int v = minutes(m);
        if (v == 0) throw new BusinessException("As horas a abonar precisam ser maiores que zero.");
        return v;
    }

    /** manual posting (calculo_011) */
    @Transactional
    public TimesheetResultDTO manualPosting(PostingDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<LocalDate> dates = dateList(b.dates());
        if (b.eventId() == null || b.eventId() == 0) throw new BusinessException("Escolha o evento.");
        Matcher m = RE_POSTING_HOURS.matcher(b.hours() == null ? "" : b.hours().trim());
        if (!m.find()) throw new BusinessException("Informe as horas (HH:MM).");
        if (!engine.routineExists(ROUTINE_POSTING))
            throw new BusinessException(
                    "A rotina de lançamento manual ainda está em migração (onda 1). Tente novamente em breve.");
        if (!timesheet.eventExists(b.eventId())) throw new BusinessException("Evento não encontrado.");
        for (LocalDate d : dates) timesheet.callManualPosting(employee, b.eventId(), minutes(m), d);
        return Recalculation.DONE.with("Lançamento feito em " + dates.size() + " dia(s).");
    }

    /* ------------------------------------------------------------------ on call */

    @Transactional(readOnly = true)
    public List<StandbyPeriodDTO> standbyList(Integer employeeId, LocalDate start, LocalDate end, CredentialsDTO who) {
        int employee = requireEmployee(employeeId, CHOOSE_EMPLOYEE, who);
        GridService.validatePeriod(start, end);
        return timesheet.standbyPeriods(employee, start, end).stream()
                .map(s -> new StandbyPeriodDTO(s.id(), STANDBY_OUT.format(s.start()), STANDBY_OUT.format(s.end())))
                .toList();
    }

    @Transactional
    public TimesheetResultDTO addStandby(StandbyCreateDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<LocalDate> dates = dateList(b.dates());
        Matcher mi = RE_TIME.matcher(b.start() == null ? "" : b.start().trim());
        Matcher mf = RE_TIME.matcher(b.end() == null ? "" : b.end().trim());
        if (!mi.find() || !mf.find()) throw new BusinessException("Informe o início e o fim do sobreaviso (HH:MM).");
        String hi = mi.group(1) + ":" + mi.group(2);
        String hf = mf.group(1) + ":" + mf.group(2);
        int turnover = hf.compareTo(hi) <= 0 ? 1 : 0; // the end before (or equal to) the start: ends the next day
        for (LocalDate d : dates) {
            LocalDateTime start = at(d, 0, mi);
            LocalDateTime end = at(d, turnover, mf);
            StandbyPeriod overlap = timesheet.standbyOverlap(employee, start, end);
            if (overlap != null)
                throw new BusinessException("Já existe sobreaviso de " + STANDBY_OVERLAP.format(overlap.start())
                        + " a " + STANDBY_OVERLAP.format(overlap.end()) + " que se sobrepõe a " + DateUtils.br(d)
                        + ".");
            timesheet.insertStandbyEmployee(timesheet.insertStandby(start, end), employee);
        }
        String message = "Sobreaviso de " + hi + " a " + hf + " incluído em " + dates.size() + " dia(s).";
        if (!engine.engineAvailable()) return Recalculation.NOT_DONE.with(message);
        return recalculate(employee, dates.get(0), dates.get(dates.size() - 1).plusDays(turnover))
                .with(message);
    }

    @Transactional
    public TimesheetResultDTO deleteStandby(StandbyDeleteDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<Integer> ids = b.ids() == null
                ? List.of()
                : b.ids().stream().filter(Objects::nonNull).toList();
        if (ids.isEmpty()) throw new BusinessException("Escolha o sobreaviso a excluir.");
        StandbyRange range = timesheet.standbyRange(employee, ids);
        if (range == null || range.count() == 0) throw new NotFoundException("Sobreaviso não encontrado.");
        timesheet.deleteStandbyEmployee(employee, ids);
        // the period only goes away when no employee is left on it
        timesheet.deleteOrphanStandby(ids);
        if (!engine.engineAvailable()) return Recalculation.NOT_DONE.with("Sobreaviso excluído.");
        return recalculate(employee, range.start(), range.end()).with("Sobreaviso excluído.");
    }

    /* ------------------------------------------------------------------ calculate / restore */

    @Transactional
    public TimesheetResultDTO calculate(CalculateDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        GridService.validatePeriod(b.start(), b.end());
        if (!engine.engineAvailable())
            throw new BusinessException(
                    "O motor de cálculo ainda está em migração. Os eventos mostrados são os últimos calculados pelo sistema anterior.");
        return recalculate(employee, b.start(), b.end()).with("Período recalculado.");
    }

    @Transactional
    public TimesheetResultDTO restore(RestoreDTO b, CredentialsDTO who) {
        int employee = requireEmployee(b.employeeId(), CHOOSE_EMPLOYEE, who);
        List<LocalDate> dates = dateList(b.dates());
        RestoreDTO.Options o =
                b.options() == null ? new RestoreDTO.Options(false, false, false, false, false, false) : b.options();
        AlignCleanup clean = new AlignCleanup(
                flag(o.punches()), flag(o.schedule()), flag(o.activity()), flag(o.rollover()), flag(o.parameter()));
        if (clean.equals(AlignCleanup.NONE))
            throw new BusinessException("Marque o que deseja restaurar (batidas incluídas, horário, atividade...).");
        if (!engine.engineAvailable())
            throw new BusinessException("A restauração usa o motor de cálculo, que ainda está em migração.");
        return recalculate(employee, dates.get(0), dates.get(dates.size() - 1), !o.allowances(), clean)
                .with("Dias restaurados e recalculados.");
    }

    /* ------------------------------------------------------------------ approving suggestions */

    @Transactional
    public TimesheetResultDTO approveSuggestions(ApproveSuggestionsDTO b, CredentialsDTO who) {
        List<ApproveSuggestionsDTO.Item> items = b.items() == null ? List.of() : b.items();
        if (b.employeeId() == null || b.employeeId() == 0 || items.isEmpty())
            throw new BusinessException("Nenhuma sugestão selecionada.");
        int employee = b.employeeId();
        scope.checkPerson(who, employee);
        boolean original = engine.routineExists(ROUTINE_PUNCH);
        int[] counts = {0, 0}; // included, disregarded
        TreeSet<LocalDate> dates = new TreeSet<>();
        for (ApproveSuggestionsDTO.Item it : items) {
            if (it == null || it.date() == null) continue;
            approveDay(employee, it, b.justificationId(), original, counts);
            dates.add(it.date());
        }
        Recalculation r = dates.isEmpty() ? Recalculation.NONE : recalculate(employee, dates.first(), dates.last());
        return r.with(counts[0] + " batida(s) incluída(s)"
                + (counts[1] != 0 ? " e " + counts[1] + " repetida(s) desconsiderada(s)" : "")
                + " a partir das sugestões.");
    }

    private void approveDay(
            int employee, ApproveSuggestionsDTO.Item it, Integer reason, boolean original, int[] counts) {
        LocalDate date = it.date();
        ensureControl(employee, date);
        DayControl ctl = timesheet.controlDay(employee, date);
        for (Long id : it.disregard() == null ? List.<Long>of() : it.disregard()) {
            if (id == null) continue;
            PunchInfo p = timesheet.punchOfDay(id, employee, date);
            if (p == null || !PunchType.ORIGINAL.value().equals(p.type())) continue;
            if (original)
                timesheet.callChangePunch(
                        employee,
                        p.dateTime(),
                        PunchType.DISREGARDED.value(),
                        ctl == null ? null : ctl.schedule(),
                        TimesheetDAO.activityOf(ctl),
                        p.id());
            else timesheet.setPunchType(p.id(), PunchType.DISREGARDED);
            if (reason != null) timesheet.setPunchReason(p.id(), reason);
            counts[1]++;
        }
        for (PunchHourDTO h : it.include() == null ? List.<PunchHourDTO>of() : it.include()) {
            String raw = h == null || h.time() == null ? "" : h.time();
            Matcher m = RE_TIME.matcher(raw);
            if (!m.find()) throw new BusinessException("Hora inválida na sugestão: " + raw);
            int offset = h.dayOffset() != null && h.dayOffset() == 1 ? 1 : 0;
            LocalDateTime at = at(date, offset, m);
            if (timesheet.punchExists(employee, at)) continue;
            if (original)
                timesheet.callIncludePunch(
                        employee,
                        date,
                        minutes(m),
                        offset != 0 ? PunchType.ROLLOVER_NEXT.value() : PunchType.INCLUDED.value(),
                        ctl == null ? null : ctl.schedule(),
                        TimesheetDAO.activityOf(ctl));
            else timesheet.insertPunch(employee, date, at, ctl, null, TimesheetDAO.SERIES_SUGGESTION);
            if (reason != null) timesheet.setIncludedPunchReason(employee, at, reason);
            counts[0]++;
        }
    }

    /* ------------------------------------------------------------------ recalculation (shared) */

    /** recalculates (align + compute) the period up to today, when the engine is migrated */
    public Recalculation recalculate(
            int employee, LocalDate start, LocalDate end0, boolean keepAllowances, AlignCleanup clean) {
        LocalDate today = DateUtils.todayDate();
        LocalDate end = end0.isAfter(today) ? today : end0;
        if (start.isAfter(end)) return new Recalculation(false, "Dia futuro: nada a calcular.");
        engine.importRaw(employee, start.atStartOfDay(), end.atStartOfDay());
        if (!engine.engineAvailable()) {
            if (clean == null && engine.routineExists(CalculationRoutinesDAO.ALIGN))
                engine.align(employee, start.atStartOfDay(), end.atStartOfDay());
            return new Recalculation(false, ENGINE_PENDING_WARNING);
        }
        engine.align(employee, start.atStartOfDay(), end.atStartOfDay(), clean);
        engine.compute(employee, start.atStartOfDay(), end.atStartOfDay(), keepAllowances);
        return Recalculation.DONE;
    }

    public Recalculation recalculate(int employee, LocalDate start, LocalDate end) {
        return recalculate(employee, start, end, true, null);
    }

    /** the day control row exists (opens the day with the employee's schedule and parameter) */
    void ensureControl(int employee, LocalDate day) {
        if (timesheet.controlRowId(employee, day) != null) return;
        EmployeeRow e = grid.employee(employee);
        timesheet.insertControl(employee, day, e.scheduleCode(), e.parameterId());
    }

    /* ------------------------------------------------------------------ helpers */

    /** the employee (0/absent = the message), in the caller's companies */
    private int requireEmployee(Integer employeeId, String message, CredentialsDTO who) {
        if (employeeId == null || employeeId == 0) throw new BusinessException(message);
        scope.checkPerson(who, employeeId);
        return employeeId;
    }

    /** the selected days: at least one, at most 62, without repeating, in order */
    static List<LocalDate> dateList(List<LocalDate> input) {
        List<LocalDate> arr = input == null
                ? List.of()
                : input.stream().filter(Objects::nonNull).toList();
        if (arr.isEmpty())
            throw new BusinessException("Selecione pelo menos um dia (marque a caixinha ao lado da data).");
        if (arr.size() > MAX_DAYS) throw new BusinessException("Selecione no máximo " + MAX_DAYS + " dias por vez.");
        return new ArrayList<>(new TreeSet<>(arr));
    }

    /** the hours with a time typed */
    static List<PunchHourDTO> filledHours(List<PunchHourDTO> hours) {
        List<PunchHourDTO> out = new ArrayList<>();
        if (hours != null)
            for (PunchHourDTO h : hours)
                if (h != null && h.time() != null && !h.time().trim().isEmpty()) out.add(h);
        return out;
    }

    /** -1, 0 or 1; anything else is 0 */
    static int offset(Integer dayOffset) {
        return dayOffset != null && dayOffset >= -1 && dayOffset <= 1 ? dayOffset : 0;
    }

    /** I (same day), > (next day) or < (previous day) */
    static String includedType(int offset) {
        return offset == 1
                ? PunchType.ROLLOVER_NEXT.value()
                : offset == -1 ? PunchType.ROLLOVER_PREVIOUS.value() : PunchType.INCLUDED.value();
    }

    /** the date-time of "HH:MM" (groups 1 and 2) on the day moved by the offset */
    static LocalDateTime at(LocalDate day, int offset, Matcher hhmm) {
        return day.plusDays(offset).atTime(Integer.parseInt(hhmm.group(1)), Integer.parseInt(hhmm.group(2)));
    }

    static int minutes(Matcher hhmm) {
        return Integer.parseInt(hhmm.group(1)) * 60 + Integer.parseInt(hhmm.group(2));
    }

    private static int flag(boolean b) {
        return b ? 1 : 0;
    }

    private static PunchType punchTypeOf(String code) {
        try {
            return PunchType.of(code);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

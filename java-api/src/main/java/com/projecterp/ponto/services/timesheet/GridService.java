package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.timesheet.GridDAO;
import com.projecterp.ponto.dao.timesheet.GridDAO.ColumnEventRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.DayControlRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.EmployeeRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.EventRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.ParameterRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.PunchRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.ScheduleRow;
import com.projecterp.ponto.dao.timesheet.GridDAO.WeekdaySchedule;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.enums.DayActivity;
import com.projecterp.ponto.enums.DayStatus;
import com.projecterp.ponto.enums.EventSource;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The timesheet grid day by day (old montarGrade): punches, events by column, allowances and the status of each day.
 * Used by the timesheet screen, the time card and reports, the routines (daily point), the closure documents and the
 * app's time calculation. The caller checks the company scope of the employee; the period is validated here (62 days).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class GridService {
    public static final List<String> WEEKDAYS =
            List.of("Domingo", "Segunda-Feira", "Terça-Feira", "Quarta-Feira", "Quinta-Feira", "Sexta-Feira", "Sábado");

    /** "Sem jornada": the weekday has no entry in the schedule */
    public static final String NO_WORKDAY = "Sem jornada";

    public static final String EMPLOYEE_NOT_FOUND = "Colaborador não encontrado.";

    private static final DateTimeFormatter MINUTE_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final GridDAO grid;
    private final CalculationRoutinesDAO engine;

    /** the employee header row; 404 when he does not exist */
    @Transactional(readOnly = true)
    public EmployeeRow employee(int employeeId) {
        EmployeeRow e = grid.employee(employeeId);
        if (e == null) throw new NotFoundException(EMPLOYEE_NOT_FOUND);
        return e;
    }

    /** 422 with the old message when the period is not a valid grid period */
    public static void validatePeriod(LocalDate start, LocalDate end) {
        String error = PeriodRules.gridPeriodError(start, end);
        if (error != null) throw new BusinessException(error);
    }

    /** the grid of the employee; start/end null = the company period moved until today */
    @Transactional(readOnly = true)
    public GridDTO build(int employeeId, LocalDate start, LocalDate end, boolean showDisregarded) {
        EmployeeRow emp = employee(employeeId);
        Period period = start == null || end == null ? defaultPeriod(emp) : new Period(start, end);
        validatePeriod(period.start(), period.end());
        Data data = load(emp, period);
        Totals totals = new Totals(data.columns().titles().size());
        List<GridDTO.Day> days = new ArrayList<>();
        for (LocalDate day = period.start(); !day.isAfter(period.end()); day = day.plusDays(1))
            days.add(day(day, emp, data, totals, showDisregarded));
        return new GridDTO(
                new PeriodDTO(period.start(), period.end()),
                engine.engineAvailable(),
                grid.bankAlreadyClosed(employeeId, period.end()),
                employeeDto(emp),
                data.columns().titles(),
                hhmmOrNull(totals.columns),
                totals.others.entrySet().stream()
                        .map(e -> new GridDTO.OtherTotal(e.getKey(), PeriodRules.hhmm(e.getValue())))
                        .toList(),
                DayActivity.labels(),
                days);
    }

    /* ------------------------------------------------------------------ steps */

    /** everything the grid reads, grouped by day */
    private record Data(
            Map<LocalDate, DayControlRow> controls,
            Map<LocalDate, List<PunchRow>> punches,
            Map<LocalDate, List<SourcedEvent>> events,
            Map<LocalDate, GridDAO.AllowanceRow> allowances,
            Map<Integer, ScheduleRow> schedules,
            Map<Integer, ParameterRow> parameters,
            Set<Integer> absenceEvents,
            Columns columns,
            Map<String, GridDTO.Location> locations) {}

    private record SourcedEvent(EventRow row, EventSource source) {}

    /** the titles of the columns with at least one event and the column of each event (last column wins) */
    private record Columns(List<String> titles, Map<Integer, Integer> indexByEvent) {}

    /** period totals: per column and the other events by description (in the order they appear) */
    private static final class Totals {
        final long[] columns;
        final Map<String, Long> others = new LinkedHashMap<>();

        Totals(int n) {
            columns = new long[n];
        }
    }

    private Data load(EmployeeRow emp, Period p) {
        int id = emp.id();
        Map<LocalDate, DayControlRow> controls = new HashMap<>();
        for (DayControlRow c : grid.dayControls(id, p.start(), p.end())) controls.put(c.day(), c);
        Map<LocalDate, List<PunchRow>> punches = new HashMap<>();
        for (PunchRow r : grid.punches(id, p.start(), p.end()))
            punches.computeIfAbsent(r.day(), k -> new ArrayList<>()).add(r);
        Map<LocalDate, List<SourcedEvent>> events = new HashMap<>();
        addEvents(events, grid.events(id, p.start(), p.end()), EventSource.CALCULATION);
        addEvents(events, grid.allowanceEvents(id, p.start(), p.end()), EventSource.ALLOWANCE);
        addEvents(events, grid.postings(id, p.start(), p.end()), EventSource.POSTING);
        Map<LocalDate, GridDAO.AllowanceRow> allowances = new HashMap<>();
        for (GridDAO.AllowanceRow a : grid.allowances(id, p.start(), p.end())) allowances.put(a.day(), a);
        Map<Integer, ScheduleRow> schedules = new HashMap<>();
        for (ScheduleRow s : grid.schedules()) schedules.put(s.code(), s);
        Map<Integer, ParameterRow> parameters = new HashMap<>();
        Set<Integer> absence = new HashSet<>();
        for (ParameterRow r : grid.parameters()) {
            parameters.put(r.id(), r);
            if (r.absenceEvent() != null && r.absenceEvent() != 0) absence.add(r.absenceEvent());
        }
        return new Data(
                controls,
                punches,
                events,
                allowances,
                schedules,
                parameters,
                absence,
                columns(grid.columnEvents(emp.parameterId())),
                locations(id, p));
    }

    private static void addEvents(Map<LocalDate, List<SourcedEvent>> m, List<EventRow> rows, EventSource source) {
        for (EventRow r : rows)
            m.computeIfAbsent(r.day(), k -> new ArrayList<>()).add(new SourcedEvent(r, source));
    }

    private static Columns columns(List<ColumnEventRow> rows) {
        Map<String, List<Integer>> byColumn = new LinkedHashMap<>();
        Map<String, String> titleOf = new LinkedHashMap<>();
        for (ColumnEventRow r : rows) {
            String key = r.sequence() + "\u0000" + r.title();
            titleOf.put(key, r.title());
            List<Integer> l = byColumn.computeIfAbsent(key, k -> new ArrayList<>());
            if (r.event() != null && r.event() != 0) l.add(r.event());
        }
        List<String> titles = new ArrayList<>();
        Map<Integer, Integer> index = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> e : byColumn.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            int i = titles.size();
            titles.add(titleOf.get(e.getKey()));
            for (Integer ev : e.getValue()) index.put(ev, i);
        }
        return new Columns(titles, index);
    }

    /** GPS of the app punches by minute */
    private Map<String, GridDTO.Location> locations(int employeeId, Period p) {
        Map<String, GridDTO.Location> m = new HashMap<>();
        for (GridDAO.LocationRow l : grid.locations(employeeId, p.start(), p.end()))
            m.put(
                    MINUTE_KEY.format(l.dateTime()),
                    new GridDTO.Location(
                            l.lat(),
                            l.lng(),
                            l.accuracy() == null
                                    ? null
                                    : Math.round(l.accuracy().doubleValue())));
        return m;
    }

    private GridDTO.Day day(LocalDate day, EmployeeRow emp, Data data, Totals totals, boolean showDisregarded) {
        int weekday = day.getDayOfWeek().getValue() % 7;
        DayControlRow ctl = data.controls().get(day);
        Integer activity = ctl == null ? null : ctl.activity();
        Integer schedule = ctl != null && ctl.schedule() != null ? ctl.schedule() : emp.scheduleCode();
        List<GridDTO.Punch> punches = punches(day, data.punches().getOrDefault(day, List.of()), showDisregarded, data);
        long valid = punches.stream()
                .filter(m ->
                        m.type().equals(PunchType.ORIGINAL.value()) || m.type().equals(PunchType.INCLUDED.value()))
                .count();
        boolean missing = punches.stream().anyMatch(m -> m.type().equals(PunchType.MISSING.value()));
        long[] cols = new long[data.columns().titles().size()];
        List<GridDTO.OtherEvent> others = new ArrayList<>();
        boolean absence = false;
        List<SourcedEvent> events = data.events().getOrDefault(day, List.of());
        for (SourcedEvent se : events) {
            EventRow e = se.row();
            if (data.absenceEvents().contains(e.event())) absence = true;
            Integer i = data.columns().indexByEvent().get(e.event());
            if (i != null) {
                cols[i] += e.total();
                totals.columns[i] += e.total();
            } else {
                others.add(new GridDTO.OtherEvent(e.code(), e.description(), PeriodRules.hhmm(e.total())));
                totals.others.merge(String.valueOf(e.description()), e.total(), Long::sum);
            }
        }
        Integer parameterId = ctl != null && ctl.parameter() != null ? ctl.parameter() : emp.parameterId();
        ParameterRow parameter = parameterId == null ? null : data.parameters().get(parameterId);
        GridDAO.AllowanceRow allowance = data.allowances().get(day);
        return new GridDTO.Day(
                day,
                WEEKDAYS.get(weekday),
                weekday,
                status(ctl, activity, absence, valid, missing),
                workday(data.schedules().get(schedule), weekday),
                schedule,
                activity,
                DayActivity.labelOf(activity),
                parameter == null ? null : parameter.code(),
                parameter == null ? null : parameter.id(),
                punches,
                hhmmOrNull(cols),
                others,
                dayEvents(events),
                allowance == null
                        ? null
                        : new GridDTO.Allowance(PeriodRules.hhmm(allowance.total()), allowance.reason()));
    }

    /** the punch marks as the screen shows them (disregarded ones only when asked; rollover types become I) */
    private static List<GridDTO.Punch> punches(LocalDate day, List<PunchRow> rows, boolean showDisregarded, Data data) {
        List<GridDTO.Punch> out = new ArrayList<>();
        for (PunchRow r : rows) {
            if (!showDisregarded && PunchType.DISREGARDED.value().equals(r.type())) continue;
            PunchType t = PunchType.of(r.type());
            String type =
                    PunchType.VALID.contains(t) && t != PunchType.ORIGINAL ? PunchType.INCLUDED.value() : r.type();
            LocalDateTime dtm = r.dateTime();
            LocalDate punchDay = dtm.toLocalDate();
            String key = MINUTE_KEY.format(dtm);
            out.add(new GridDTO.Punch(
                    r.id(),
                    key.substring(11),
                    type,
                    punchDay.equals(day) ? 0 : punchDay.isAfter(day) ? 1 : -1,
                    PunchType.ORIGINAL.value().equals(type) ? r.series() : null,
                    data.locations().get(key),
                    r.justification()));
        }
        return out;
    }

    /** "HH:MM - HH:MM" of the schedule on the weekday (exit, or the meal exit when there is no exit) */
    private static String workday(ScheduleRow s, int weekday) {
        if (s == null) return NO_WORKDAY;
        WeekdaySchedule w = s.weekdays().get(weekday);
        if (w.entry() == null) return NO_WORKDAY;
        Integer end = w.exit() != null ? w.exit() : w.mealExit();
        return PeriodRules.hhmm(w.entry()) + " - " + Objects.toString(PeriodRules.hhmm(end), "null");
    }

    static DayStatus status(DayControlRow ctl, Integer activity, boolean absence, long valid, boolean missing) {
        if (ctl == null) return DayStatus.NOT_CALCULATED;
        DayActivity a = DayActivity.of(activity);
        if (a != null)
            switch (a) {
                case DAY_OFF, REST, COMPENSATED, BRIDGE -> {
                    return DayStatus.DAY_OFF;
                }
                case HOLIDAY -> {
                    return DayStatus.HOLIDAY;
                }
                case VACATION -> {
                    return DayStatus.VACATION;
                }
                case LEAVE, MATERNITY -> {
                    return DayStatus.LEAVE;
                }
                case DISMISSED -> {
                    return DayStatus.DISMISSED;
                }
                default -> {
                    // normal day and compensation credit: status by the punches
                }
            }
        if (absence && valid == 0) return DayStatus.ABSENCE;
        if (missing || valid % 2 == 1) return DayStatus.ALERT;
        return DayStatus.OK;
    }

    /** the events of the day with a positive total, by event code */
    private static List<GridDTO.DayEvent> dayEvents(List<SourcedEvent> events) {
        return events.stream()
                .filter(se -> se.row().total() > 0)
                .map(se -> new GridDTO.DayEvent(
                        se.row().event(),
                        se.row().code(),
                        se.row().description(),
                        se.row().total(),
                        PeriodRules.hhmm(se.row().total()),
                        se.source()))
                .sorted(Comparator.comparing(GridDTO.DayEvent::code, Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
    }

    private static List<String> hhmmOrNull(long[] values) {
        List<String> out = new ArrayList<>();
        for (long v : values) out.add(v != 0 ? PeriodRules.hhmm(v) : null);
        return out;
    }

    private static Period defaultPeriod(EmployeeRow e) {
        return PeriodRules.defaultPeriod(
                e.periodStart() == null ? null : e.periodStart().toLocalDate(),
                e.periodEnd() == null ? null : e.periodEnd().toLocalDate(),
                DateUtils.todayDate());
    }

    private static GridDTO.Employee employeeDto(EmployeeRow e) {
        return new GridDTO.Employee(
                e.id(),
                e.name(),
                e.badge(),
                e.payrollCode(),
                e.company(),
                e.companyId(),
                e.dismissed(),
                new PeriodDTO(
                        e.periodStart() == null ? null : e.periodStart().toLocalDate(),
                        e.periodEnd() == null ? null : e.periodEnd().toLocalDate()),
                e.admission() == null ? null : e.admission().toLocalDate());
    }
}

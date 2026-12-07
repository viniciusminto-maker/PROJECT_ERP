package com.projecterp.ponto.services.timesheet;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.DayControl;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.DayPunch;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.EventTotal;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.PlannedTime;
import com.projecterp.ponto.dao.timesheet.TimesheetDAO.SchedulePlan;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO.DaySuggestion;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO.Disregard;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO.Habit;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO.Result;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO.SuggestedPunch;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.enums.SuggestionKind;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.model.PeriodRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/*
 * Smart punch suggestion of the timesheet (GET /api/timesheet/suggestions): for each day with a missing punch, the
 * candidates from the planned schedule (keeping the interval, the employee's lunch habit, completing the day's load),
 * each one simulated in the engine inside a savepoint; the transaction is always rolled back at the end, nothing is
 * kept. Same rules and texts as before.
 */
@Service
@RequiredArgsConstructor
public class TimesheetSuggestionService {
    /** two punches up to this many minutes apart are the same punch repeated */
    static final int DUP_MIN = 5;

    /** the lunch habit counts when it is this close to the planned meal exit (minutes) */
    static final int HABIT_TOLERANCE = 90;

    /** days of history (with exactly 4 punches) needed to know the lunch habit */
    static final int HABIT_MIN_DAYS = 5;

    /** the adjustment by the simulation is tried at most this many times */
    static final int MAX_ADJUSTMENTS = 3;

    static final int DAY_MINUTES = 1440;
    static final List<String> WEEKDAY_KEYS = List.of("dom", "seg", "ter", "qua", "qui", "sex", "sab");
    static final List<Double> DEFAULT_PLAN = List.of(480.0, 720.0, 780.0, 1020.0);

    private final TimesheetDAO timesheet;
    private final GridService grid;
    private final CalculationRoutinesDAO engine;
    private final TimesheetService timesheetService;
    private final CompanyScopeService scope;

    /** a position of the day (minutes from 00:00 of the day; -1440..2880) */
    static final class Slot {
        double abs;
        boolean exists;
        String reason;

        Slot(double abs, boolean exists, String reason) {
            this.abs = abs;
            this.exists = exists;
            this.reason = reason;
        }

        Slot copy() {
            return new Slot(abs, exists, reason);
        }
    }

    /** a punch of a candidate: time, day offset, reason and its position in the schedule (-1 = fallback) */
    static final class Candidate {
        String time;
        int dayOffset;
        String reason;
        final int position;

        Candidate(double abs, String reason, int position) {
            setAbs(abs);
            this.reason = reason;
            this.position = position;
        }

        void setAbs(double abs) {
            int d = (int) Math.floor(abs / DAY_MINUTES);
            this.dayOffset = d;
            this.time = PeriodRules.hhmm(abs - (double) d * DAY_MINUTES);
        }

        double abs() {
            return (double) dayOffset * DAY_MINUTES
                    + Integer.parseInt(time.substring(0, 2)) * 60
                    + Integer.parseInt(time.substring(3));
        }

        Candidate copy() {
            Candidate c = new Candidate(0, reason, position);
            c.time = time;
            c.dayOffset = dayOffset;
            return c;
        }

        SuggestedPunch dto() {
            return new SuggestedPunch(time, dayOffset, reason);
        }
    }

    /** a valid punch of the day with its absolute position */
    record ValidPunch(long id, String time, String type, double abs) {}

    /** what all days of one call share */
    private record Context(
            int employee, boolean simulating, Map<Integer, SchedulePlan> plans, Habit habit, GridDTO grid) {}

    /** the best candidate so far (smallest sum of deviation minutes in the simulation) */
    private static final class Best {
        List<Candidate> candidate;
        List<EventTotal> deviation;
        long minutes;
        boolean found;
    }

    /** the suggestion of a day: punches to include and the simulation result */
    private static final class DayPick {
        List<Candidate> include = new ArrayList<>();
        Result result;
    }

    /** suggestions of the period; simulate=false (or no engine) gives the first candidate without simulating */
    @Transactional
    public SuggestionsDTO suggestions(
            Integer employeeId, LocalDate start, LocalDate end, boolean simulate, CredentialsDTO who) {
        if (employeeId == null || employeeId == 0) throw new BusinessException(TimesheetService.CHOOSE_EMPLOYEE);
        scope.checkPerson(who, employeeId);
        GridDTO g = grid.build(employeeId, start, end, false);
        Map<Integer, SchedulePlan> plans = new HashMap<>();
        for (SchedulePlan p : timesheet.schedulePlans()) plans.put(p.code(), p);
        Habit habit = habit(employeeId, g.period().start(), g.period().end());
        boolean simulating = simulate && engine.engineAvailable();
        if (simulating) TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        Context ctx = new Context(employeeId, simulating, plans, habit, g);
        List<DaySuggestion> out = new ArrayList<>();
        for (GridDTO.Day d : g.days()) {
            DaySuggestion s = daySuggestion(ctx, d);
            if (s != null) out.add(s);
        }
        return new SuggestionsDTO(g.period(), out, habit, simulating);
    }

    /* ------------------------------------------------------------------ the lunch habit */

    /** the median second punch of the days with exactly 4 punches (60 days back), with at least 5 days */
    private Habit habit(int employee, LocalDate start, LocalDate end) {
        Map<LocalDate, List<DayPunch>> byDay = new LinkedHashMap<>();
        for (DayPunch p : timesheet.validPunches(employee, start, end))
            byDay.computeIfAbsent(p.day(), k -> new ArrayList<>()).add(p);
        List<Integer> seconds = new ArrayList<>();
        for (Map.Entry<LocalDate, List<DayPunch>> e : byDay.entrySet())
            if (e.getValue().size() == 4) {
                Duration d = Duration.between(
                        e.getKey().atStartOfDay(), e.getValue().get(1).dateTime());
                seconds.add((int) Math.round(d.getSeconds() / 60.0));
            }
        if (seconds.size() < HABIT_MIN_DAYS) return null;
        List<Integer> sorted = new ArrayList<>(seconds);
        sorted.sort(Integer::compare);
        return new Habit(sorted.get(sorted.size() / 2), seconds.size());
    }

    /* ------------------------------------------------------------------ one day */

    private DaySuggestion daySuggestion(Context ctx, GridDTO.Day d) {
        List<ValidPunch> valid = validPunches(d.punches());
        boolean missing =
                d.punches().stream().anyMatch(m -> PunchType.MISSING.value().equals(m.type())) || valid.size() % 2 == 1;
        if (!missing || valid.isEmpty()) return null;
        List<Disregard> disregard = new ArrayList<>();
        List<ValidPunch> business = withoutRepeated(valid, disregard);
        SchedulePlan plan = d.schedule() == null ? null : ctx.plans().get(d.schedule());
        String weekday = WEEKDAY_KEYS.get(d.weekdayIndex());
        DayPick pick = new DayPick();
        if (plan != null && entry(plan, weekday) != null && business.size() % 2 == 1)
            pickByPlannedSchedule(ctx, d, plannedOf(plan, weekday, false), business, disregard, pick);
        // fallback: still odd (no workday, day off with punches, punches outside the planned fit)? completes the pair
        // by the day's schedule, another day of the period or 08:00/12:00/13:00/17:00
        if (pick.include.isEmpty() && business.size() % 2 == 1) pickFallback(ctx, plan, weekday, business, pick);
        if (pick.include.isEmpty() && disregard.isEmpty()) return null;
        return new DaySuggestion(
                d.date(),
                d.weekday(),
                d.workday(),
                valid.stream().map(ValidPunch::time).toList(),
                pick.include.stream().map(Candidate::dto).toList(),
                disregard,
                pick.result);
    }

    /** the valid punches (original and included) with the absolute position in minutes, in order */
    static List<ValidPunch> validPunches(List<GridDTO.Punch> punches) {
        List<ValidPunch> l = new ArrayList<>();
        for (GridDTO.Punch m : punches) {
            if (!PunchType.ORIGINAL.value().equals(m.type())
                    && !PunchType.INCLUDED.value().equals(m.type())) continue;
            double abs = (double) m.dayOffset() * DAY_MINUTES
                    + Integer.parseInt(m.time().substring(0, 2)) * 60
                    + Integer.parseInt(m.time().substring(3));
            l.add(new ValidPunch(m.id(), m.time(), m.type(), abs));
        }
        l.sort((a, b) -> Double.compare(a.abs(), b.abs()));
        return l;
    }

    /** drops the repeated punches (up to DUP_MIN minutes after the previous one; the clock one goes) */
    static List<ValidPunch> withoutRepeated(List<ValidPunch> valid, List<Disregard> disregard) {
        List<ValidPunch> out = new ArrayList<>();
        for (ValidPunch v : valid) {
            ValidPunch last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && v.abs() - last.abs() <= DUP_MIN) {
                boolean vOriginal = PunchType.ORIGINAL.value().equals(v.type());
                ValidPunch remove = vOriginal ? v : PunchType.ORIGINAL.value().equals(last.type()) ? last : null;
                if (remove != null) {
                    disregard.add(new Disregard(
                            remove.id(),
                            remove.time(),
                            "batida repetida (" + number(v.abs() - last.abs()) + " min da outra)"));
                    if (remove == last) out.set(out.size() - 1, v);
                    continue;
                }
            }
            out.add(v);
        }
        return out;
    }

    /* ------------------------------------------------------------------ by the planned schedule */

    private void pickByPlannedSchedule(
            Context ctx,
            GridDTO.Day d,
            List<Double> planned,
            List<ValidPunch> business,
            List<Disregard> disregard,
            DayPick pick) {
        List<Double> existing = business.stream().map(ValidPunch::abs).toList();
        int[] occupied = sortedInsert(existing, planned);
        if (occupied == null) return;
        List<Slot> seq0 = new ArrayList<>();
        for (int j = 0; j < planned.size(); j++)
            seq0.add(
                    occupied[j] >= 0
                            ? new Slot(existing.get(occupied[j]), true, null)
                            : new Slot(planned.get(j), false, null));
        List<List<Candidate>> candidates = new ArrayList<>();
        for (List<Slot> c : dayCandidates(planned, seq0, ctx.habit())) candidates.add(missingPunches(c));
        Best best = simulateCandidates(ctx, d, candidates, disregard);
        adjustBySimulation(ctx, d, planned, existing, disregard, best);
        if (!best.found) return;
        pick.include = new ArrayList<>(best.candidate);
        pick.result = resultOf(best);
    }

    private static Result resultOf(Best best) {
        if (best.deviation == null) return null;
        if (best.minutes == 0) return new Result(true, "fecha o dia sem atraso e sem hora extra");
        List<String> parts = new ArrayList<>();
        for (EventTotal x : best.deviation)
            parts.add(String.valueOf(x.description()).toLowerCase(Locale.ROOT) + " " + PeriodRules.hhmm(x.minutes()));
        return new Result(false, "mesmo assim fica: " + String.join(", ", parts) + " (vem das batidas que já existem)");
    }

    /** the candidate sequences of the day (planned, keeping the interval, lunch habit, completing the load) */
    static List<List<Slot>> dayCandidates(List<Double> prev, List<Slot> seq0, Habit habit) {
        List<List<Slot>> out = new ArrayList<>();
        out.add(copy(seq0, "horário previsto"));
        double workload = prev.size() == 4
                ? (prev.get(1) - prev.get(0)) + (prev.get(3) - prev.get(2))
                : prev.size() >= 2 ? prev.get(1) - prev.get(0) : Double.NaN;
        if (prev.size() == 4) addLunchCandidates(out, prev, seq0, habit);
        for (List<Slot> base : new ArrayList<>(out)) {
            List<Slot> c = copy(base, null);
            double diff = workload - workTotal(c);
            if (diff == 0 || Double.isNaN(diff)) continue;
            int j = -1;
            for (int k = c.size() - 1; k >= 0 && j < 0; k--) if (!c.get(k).exists && k % 2 == 1) j = k;
            for (int k = 0; k < c.size() && j < 0; k++) if (!c.get(k).exists && k % 2 == 0) j = k;
            if (j < 0) continue;
            c.get(j).abs += j % 2 == 1 ? diff : -diff;
            c.get(j).reason = "completa a carga do dia (" + PeriodRules.hhmm(workload) + ")";
            out.add(c);
        }
        return keepOrderedAndUnique(out);
    }

    private static void addLunchCandidates(List<List<Slot>> out, List<Double> prev, List<Slot> seq0, Habit habit) {
        double inter = prev.get(2) - prev.get(1);
        if (seq0.get(1).exists != seq0.get(2).exists) {
            List<Slot> c = copy(seq0, "horário previsto");
            String reason = "mantém o intervalo previsto (" + PeriodRules.hhmm(inter) + ")";
            if (!c.get(1).exists) {
                c.get(1).abs = c.get(2).abs - inter;
                c.get(1).reason = reason;
            } else {
                c.get(2).abs = c.get(1).abs + inter;
                c.get(2).reason = reason;
            }
            out.add(c);
        }
        if (!seq0.get(1).exists
                && !seq0.get(2).exists
                && habit != null
                && Math.abs(habit.mealExit() - prev.get(1)) <= HABIT_TOLERANCE) {
            List<Slot> c = copy(seq0, "horário previsto");
            c.get(1).abs = habit.mealExit();
            c.get(1).reason = "costume do colaborador no almoço";
            c.get(2).abs = habit.mealExit() + inter;
            c.get(2).reason = "costume no almoço, com o intervalo previsto";
            out.add(c);
        }
    }

    /** moves the new punches to keep the order, keeps the ascending ones inside -1440..2880, without repeating */
    private static List<List<Slot>> keepOrderedAndUnique(List<List<Slot>> out) {
        String adjusted = " (ajustado para manter a ordem)";
        List<List<Slot>> ok = new ArrayList<>();
        for (List<Slot> c : out) {
            for (int j = 1; j < c.size(); j++)
                if (!c.get(j).exists && c.get(j).abs <= c.get(j - 1).abs) {
                    c.get(j).abs = c.get(j - 1).abs + 1;
                    c.get(j).reason = c.get(j).reason + adjusted;
                }
            for (int j = c.size() - 2; j >= 0; j--)
                if (!c.get(j).exists && c.get(j).abs >= c.get(j + 1).abs) {
                    c.get(j).abs = c.get(j + 1).abs - 1;
                    c.get(j).reason = c.get(j).reason + adjusted;
                }
            boolean ascending = true;
            boolean inBand = true;
            for (int j = 1; j < c.size(); j++) if (!(c.get(j).abs > c.get(j - 1).abs)) ascending = false;
            for (Slot x : c) if (!(x.abs >= -DAY_MINUTES && x.abs < 2 * DAY_MINUTES)) inBand = false;
            if (ascending && inBand) ok.add(c);
        }
        Set<List<Double>> seen = new HashSet<>();
        List<List<Slot>> unique = new ArrayList<>();
        for (List<Slot> c : ok) if (seen.add(c.stream().map(s -> s.abs).toList())) unique.add(c);
        return unique;
    }

    private static List<Slot> copy(List<Slot> l, String reasonOfNew) {
        List<Slot> o = new ArrayList<>();
        for (Slot x : l) {
            Slot y = x.copy();
            if (reasonOfNew != null && !x.exists && y.reason == null) y.reason = reasonOfNew;
            o.add(y);
        }
        return o;
    }

    private static double workTotal(List<Slot> s) {
        if (s.size() < 2) return Double.NaN;
        return s.size() == 4
                ? (s.get(1).abs - s.get(0).abs) + (s.get(3).abs - s.get(2).abs)
                : s.get(1).abs - s.get(0).abs;
    }

    /** the punches missing in the candidate (time/offset, reason and the position j in the schedule) */
    private static List<Candidate> missingPunches(List<Slot> c) {
        List<Candidate> out = new ArrayList<>();
        for (int j = 0; j < c.size(); j++)
            if (!c.get(j).exists) out.add(new Candidate(c.get(j).abs, c.get(j).reason, j));
        return out;
    }

    /** without simulating: the first candidate; simulating: the smallest deviation (stops at the first without any) */
    private Best simulateCandidates(
            Context ctx, GridDTO.Day d, List<List<Candidate>> candidates, List<Disregard> disregard) {
        Best best = new Best();
        for (List<Candidate> c : candidates) {
            if (!ctx.simulating()) {
                best.candidate = c;
                best.deviation = null;
                best.minutes = 0;
                best.found = true;
                break;
            }
            List<EventTotal> ev = simulateDay(ctx.employee(), d.date(), c, disregard);
            long min = sum(ev, null);
            if (!best.found || min < best.minutes) {
                best.candidate = c;
                best.deviation = ev;
                best.minutes = min;
                best.found = true;
            }
            if (min == 0) break;
        }
        return best;
    }

    /** up to 3 adjustments of the last exit (or the entry) by the late/extra balance of the simulation, while better */
    private void adjustBySimulation(
            Context ctx,
            GridDTO.Day d,
            List<Double> prev,
            List<Double> existing,
            List<Disregard> disregard,
            Best best) {
        double minEx = existing.stream().mapToDouble(Double::doubleValue).min().orElse(Double.POSITIVE_INFINITY);
        double maxEx = existing.stream().mapToDouble(Double::doubleValue).max().orElse(Double.NEGATIVE_INFINITY);
        for (int back = 0; ctx.simulating() && best.found && best.minutes > 0 && back < MAX_ADJUSTMENTS; back++) {
            long delta = sum(best.deviation, SuggestionKind.ABSENCE) - sum(best.deviation, SuggestionKind.SURPLUS);
            if (delta == 0) break;
            List<Candidate> c2 = best.candidate.stream().map(Candidate::copy).toList();
            int k = -1;
            for (int i = c2.size() - 1; i >= 0 && k < 0; i--) if (c2.get(i).position == prev.size() - 1) k = i;
            for (int i = 0; i < c2.size() && k < 0; i++) if (c2.get(i).position == 0) k = i;
            if (k < 0) break;
            Candidate ck = c2.get(k);
            boolean isEntry = ck.position == 0;
            double newValue = ck.abs() + (isEntry ? -delta : delta);
            if (isEntry ? newValue >= minEx : newValue <= maxEx) break;
            ck.setAbs(newValue);
            ck.reason = "ajustado pela simulação para fechar sem atraso e sem extra";
            List<EventTotal> ev = simulateDay(ctx.employee(), d.date(), c2, disregard);
            long min = sum(ev, null);
            if (min >= best.minutes) break;
            best.candidate = c2;
            best.deviation = ev;
            best.minutes = min;
        }
    }

    /** simulates the day with the candidate inside a savepoint (always rolled back): the deviation events */
    private List<EventTotal> simulateDay(
            int employee, LocalDate day, List<Candidate> include, List<Disregard> disregard) {
        timesheet.simulationSavepoint();
        try {
            DayControl ctl = timesheet.controlDay(employee, day);
            for (Disregard x : disregard) timesheet.setPunchType(x.id(), PunchType.DISREGARDED);
            for (Candidate h : include)
                timesheet.insertPunch(
                        employee,
                        day,
                        day.plusDays(h.dayOffset)
                                .atTime(
                                        Integer.parseInt(h.time.substring(0, 2)),
                                        Integer.parseInt(h.time.substring(3))),
                        ctl,
                        null,
                        TimesheetDAO.SERIES_SIMULATION);
            timesheet.deleteMissingMarks(employee, day);
            timesheetService.recalculate(employee, day, day);
            return timesheet.dayEventTotals(employee, day).stream()
                    .filter(x -> kind(x).deviation())
                    .toList();
        } finally {
            timesheet.simulationRollback();
        }
    }

    /* ------------------------------------------------------------------ fallback */

    /** completes the odd punch by the day's schedule, another day of the period, or the default one */
    private void pickFallback(Context ctx, SchedulePlan plan, String weekday, List<ValidPunch> business, DayPick pick) {
        List<Double> prev = plannedOf(plan, weekday, true);
        String origin = "horário previsto do dia";
        if (prev.size() < 2)
            for (GridDTO.Day o : ctx.grid().days()) {
                SchedulePlan p = o.schedule() == null ? null : ctx.plans().get(o.schedule());
                List<Double> pv = plannedOf(p, WEEKDAY_KEYS.get(o.weekdayIndex()), true);
                if (pv.size() >= 2) {
                    prev = pv;
                    origin = "horário de " + o.weekday().toLowerCase(Locale.ROOT) + " (o dia não tem jornada)";
                    break;
                }
            }
        if (prev.size() < 2) {
            prev = DEFAULT_PLAN;
            origin = "horário padrão 08:00–17:00 (sem horário cadastrado)";
        }
        Double target = padOdd(business.stream().map(ValidPunch::abs).toList(), prev);
        if (target == null) return;
        pick.include = new ArrayList<>(
                List.of(new Candidate(target, "completa a batida ímpar pelo " + origin + " — confira", -1)));
        pick.result = new Result(false, "sugestão pelo " + origin + ": confira antes de aprovar");
    }

    /*
     * Odd punches (minutes, in order): the planned time most missing (the farthest from any existing punch), without
     * repeating a punch; when there is none, 1 hour after the last one.
     */
    static Double padOdd(List<Double> existing, List<Double> prev) {
        if (existing.isEmpty() || existing.size() % 2 == 0) return null;
        Double best = null;
        double dist = -1;
        for (double p : prev) {
            double d = Double.POSITIVE_INFINITY;
            for (double u : existing) d = Math.min(d, Math.abs(p - u));
            if (d > dist && d >= 1) {
                dist = d;
                best = p;
            }
        }
        if (best == null) best = existing.get(existing.size() - 1) + 60;
        if (existing.contains(best)) best = best + 1;
        if (best < -DAY_MINUTES || best >= 2 * DAY_MINUTES) return null;
        return best;
    }

    /* ------------------------------------------------------------------ helpers */

    private static Integer entry(SchedulePlan plan, String weekday) {
        return plan.byWeekday().get(weekday).get(0).minutes();
    }

    /** planned minutes of the weekday (entry, meal exit, meal return, exit; each with its day); requireEntry: none without entry */
    static List<Double> plannedOf(SchedulePlan plan, String weekday, boolean requireEntry) {
        List<Double> out = new ArrayList<>();
        if (plan == null) return out;
        List<PlannedTime> l = plan.byWeekday().get(weekday);
        if (requireEntry && l.get(0).minutes() == null) return out;
        for (PlannedTime t : l) {
            if (t.minutes() == null) continue;
            int ref = t.reference() == null ? 0 : t.reference();
            out.add((double) ref * DAY_MINUTES + t.minutes());
        }
        return out;
    }

    /*
     * Fits the existing punches into the planned slots keeping the order with the smallest total distance (dynamic
     * programming): occupied[j] = index of the punch in slot j, or -1. null when there are more punches than slots.
     */
    static int[] sortedInsert(List<Double> abs, List<Double> slots) {
        int n = abs.size();
        int m = slots.size();
        if (n > m) return null;
        double inf = 1e15;
        double[][] dp = new double[n + 1][m + 1];
        boolean[][] used = new boolean[n + 1][m + 1];
        for (double[] l : dp) java.util.Arrays.fill(l, inf);
        for (int j = 0; j <= m; j++) dp[0][j] = 0;
        for (int i = 1; i <= n; i++)
            for (int j = i; j <= m; j++) {
                double uses = dp[i - 1][j - 1] + Math.abs(abs.get(i - 1) - slots.get(j - 1));
                double skipping = dp[i][j - 1];
                if (uses <= skipping) {
                    dp[i][j] = uses;
                    used[i][j] = true;
                } else dp[i][j] = skipping;
            }
        int[] occupied = new int[m];
        java.util.Arrays.fill(occupied, -1);
        for (int i = n, j = m; i > 0 && j > 0; ) {
            if (used[i][j]) {
                occupied[j - 1] = i - 1;
                i--;
                j--;
            } else j--;
        }
        return occupied;
    }

    /** the minutes of the events of that kind (null = every event) */
    private static long sum(List<EventTotal> ev, SuggestionKind filter) {
        long s = 0;
        for (EventTotal x : ev) if (filter == null || kind(x) == filter) s += x.minutes();
        return s;
    }

    /**
     * the event's category in the suggestion: the stored suggestion_kind (V49; kept when the event is renamed), or,
     * when it is not stored (an event created by a path that does not classify), its description as always
     * (model.EventKinds)
     */
    private static SuggestionKind kind(EventTotal x) {
        return SuggestionKind.resolve(x.suggestionKind(), x.description());
    }

    /** a whole number without ".0" */
    private static String number(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }
}

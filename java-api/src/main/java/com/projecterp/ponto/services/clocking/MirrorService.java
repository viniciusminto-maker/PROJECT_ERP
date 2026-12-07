package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dao.clocking.ClockingDAO;
import com.projecterp.ponto.dao.clocking.ClockingDAO.MirrorAllowanceRow;
import com.projecterp.ponto.dao.clocking.ClockingDAO.MirrorPunchRow;
import com.projecterp.ponto.dao.clocking.ClockingDAO.WeekdayPlan;
import com.projecterp.ponto.dtos.clocking.MirrorDTO;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.DayAllowance;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.DayPunch;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.DaySummary;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.Hours;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.Planned;
import com.projecterp.ponto.dtos.clocking.MirrorDTO.Slot;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import com.projecterp.ponto.enums.PunchType;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The simple time mirror of the app and of the web clock: recent days, one day, a period. Each punch goes to the slot
 * (entry1, exit1, entry2, exit2) whose planned time is the closest; hours = pairs of punches + allowances, against a
 * base of 8 h. A device sees only the valid punches of the day. The caller's company scope and, on a device, the
 * employee credential are checked here.
 */
@Service
@RequiredArgsConstructor
public class MirrorService {
    /** base of the day in the simple mirror (8 h) */
    static final double BASE_MINUTES = 480;

    /** at most this many recent days */
    public static final int MAX_DAYS = 30;

    static final double MINUTES_PER_DAY = 1440;

    /** a slot without planned time is this far from any punch */
    private static final double NO_PLAN_DISTANCE = 9999;

    /** before noon, a punch of a rollover day counts as the next day */
    private static final int ROLLOVER_HOUR = 12;

    private static final List<String> SLOT_KEYS = List.of("entry1", "exit1", "entry2", "exit2");

    private final ClockingDAO clocking;
    private final CompanyScopeService scope;

    /** the punches and allowances of one day of the list */
    private record DayGroup(List<MirrorPunchRow> punches, List<MirrorAllowanceRow> allowances) {
        boolean rollover() {
            return punches.stream().anyMatch(p -> p.rollover() != 0);
        }
    }

    @Transactional(readOnly = true)
    public List<DaySummary> days(int employeeId, int days, CredentialsDTO who) {
        checkAccess(employeeId, who);
        List<WeekdayPlan> plan = clocking.schedule(employeeId);
        LocalDateTime since = LocalDateTime.now(Constants.ZONE).minusDays(Math.min(MAX_DAYS, days));
        TreeMap<LocalDate, DayGroup> groups =
                group(clocking.punchesSince(employeeId, since), clocking.allowancesSince(employeeId, since));
        List<DaySummary> out = new ArrayList<>();
        for (Map.Entry<LocalDate, DayGroup> e : groups.descendingMap().entrySet())
            out.add(summary(e.getKey(), e.getValue(), plan));
        return out;
    }

    @Transactional(readOnly = true)
    public MirrorDTO.DayDetail day(int employeeId, LocalDate date, CredentialsDTO who) {
        checkAccess(employeeId, who);
        Planned planned = planned(clocking.schedule(employeeId), weekday(date));
        List<MirrorPunchRow> punches = clocking.punchesOfDay(employeeId, date);
        if (who.device())
            punches = punches.stream().filter(MirrorService::validForDevice).toList();
        List<MirrorAllowanceRow> allowances = clocking.allowancesOfDay(employeeId, date);
        boolean rollover = punches.stream().anyMatch(p -> p.rollover() != 0);
        return new MirrorDTO.DayDetail(
                date,
                punches.stream().map(MirrorService::dayPunch).toList(),
                allowances.stream().map(MirrorService::dayAllowance).toList(),
                hours(punches, allowances, rollover),
                rollover,
                planned,
                slots(punches, planned));
    }

    @Transactional(readOnly = true)
    public MirrorDTO.Period period(int employeeId, LocalDate start, LocalDate end, CredentialsDTO who) {
        checkAccess(employeeId, who);
        List<WeekdayPlan> plan = clocking.schedule(employeeId);
        TreeMap<LocalDate, DayGroup> groups = group(
                clocking.punchesOfPeriod(employeeId, start, end), clocking.allowancesOfPeriod(employeeId, start, end));
        List<DaySummary> days = new ArrayList<>();
        double worked = 0, allowance = 0, total = 0, balance = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            DaySummary s = summary(d, groups.getOrDefault(d, new DayGroup(List.of(), List.of())), plan);
            days.add(s);
            worked += s.hours().workedMinutes();
            allowance += s.hours().allowanceMinutes();
            total += s.hours().totalMinutes();
            balance += s.hours().balanceMinutes();
        }
        return new MirrorDTO.Period(
                new PeriodDTO(start, end), days, new Hours(worked, allowance, total, null, balance));
    }

    /* ------------------------------------------------------------------ steps */

    private void checkAccess(int employeeId, CredentialsDTO who) {
        scope.checkPerson(who, employeeId);
        scope.checkEmployeeCredential(who, employeeId);
    }

    private static boolean validForDevice(MirrorPunchRow p) {
        return p.type() != null
                && PunchType.validCodes().contains(p.type())
                && p.punchTime() != null
                && !Boolean.TRUE.equals(p.deleted());
    }

    private static TreeMap<LocalDate, DayGroup> group(
            List<MirrorPunchRow> punches, List<MirrorAllowanceRow> allowances) {
        TreeMap<LocalDate, DayGroup> m = new TreeMap<>();
        for (MirrorPunchRow p : punches)
            if (p.day() != null)
                m.computeIfAbsent(p.day(), k -> new DayGroup(new ArrayList<>(), new ArrayList<>()))
                        .punches()
                        .add(p);
        for (MirrorAllowanceRow a : allowances)
            if (a.day() != null)
                m.computeIfAbsent(a.day(), k -> new DayGroup(new ArrayList<>(), new ArrayList<>()))
                        .allowances()
                        .add(a);
        return m;
    }

    private static DaySummary summary(LocalDate day, DayGroup g, List<WeekdayPlan> plan) {
        int weekday = weekday(day);
        Planned planned = planned(plan, weekday);
        boolean rollover = g.rollover();
        return new DaySummary(
                day,
                weekday,
                g.punches().stream()
                        .filter(p -> !Boolean.TRUE.equals(p.deleted()))
                        .count(),
                !g.allowances().isEmpty(),
                rollover,
                planned,
                slots(g.punches(), planned),
                hours(g.punches(), g.allowances(), rollover));
    }

    static int weekday(LocalDate d) {
        return d.getDayOfWeek().getValue() % 7;
    }

    /** the planned times of the weekday (a value outside 0..1440 is ignored) */
    static Planned planned(List<WeekdayPlan> plan, int weekday) {
        if (plan.isEmpty()) return Planned.EMPTY;
        WeekdayPlan w = plan.get(weekday);
        return new Planned(minute(w.entry1()), minute(w.exit1()), minute(w.entry2()), minute(w.exit2()));
    }

    private static Double minute(Integer v) {
        return v == null || v < 0 || v > MINUTES_PER_DAY ? null : v.doubleValue();
    }

    /** each punch (by time) goes to the free slot whose planned time is the closest */
    static List<Slot> slots(List<MirrorPunchRow> punches, Planned planned) {
        Double[] plan = {planned.entry1(), planned.exit1(), planned.entry2(), planned.exit2()};
        Slot[] slots = new Slot[4];
        for (int i = 0; i < 4; i++) slots[i] = new Slot(SLOT_KEYS.get(i), plan[i], null, null, null, null);
        List<MirrorPunchRow> valid = punches.stream()
                .filter(p -> !Boolean.TRUE.equals(p.deleted()) && p.punchTime() != null)
                .sorted(Comparator.comparingInt(p -> minuteOf(p.punchTime())))
                .toList();
        for (MirrorPunchRow p : valid) {
            double min = minuteOf(p.punchTime());
            int best = -1;
            double bestDistance = Double.POSITIVE_INFINITY;
            for (int i = 0; i < 4; i++) {
                if (slots[i].minute() != null) continue;
                double distance = plan[i] == null ? NO_PLAN_DISTANCE : Math.abs(plan[i] - min);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = i;
                }
            }
            if (best >= 0)
                slots[best] = new Slot(
                        SLOT_KEYS.get(best),
                        plan[best],
                        min,
                        p.punchTime(),
                        p.id(),
                        plan[best] == null ? null : min - plan[best]);
        }
        return List.of(slots);
    }

    /** worked = pairs of punches (a rollover day moves the morning punches to the next day) + allowances, base 8 h */
    static Hours hours(List<MirrorPunchRow> punches, List<MirrorAllowanceRow> allowances, boolean rollover) {
        List<Double> times = new ArrayList<>();
        for (MirrorPunchRow p : punches) {
            if (Boolean.TRUE.equals(p.deleted()) || p.punchTime() == null) continue;
            double t = minuteOf(p.punchTime());
            if (rollover && p.punchTime().getHour() < ROLLOVER_HOUR) t += MINUTES_PER_DAY;
            times.add(t);
        }
        times.sort(null);
        double worked = 0;
        for (int i = 0; i + 1 < times.size(); i += 2) worked += Math.max(0, times.get(i + 1) - times.get(i));
        double allowance = 0;
        for (MirrorAllowanceRow a : allowances) {
            int n = a.total() == null ? 0 : a.total();
            if (n >= 0 && n < MINUTES_PER_DAY) allowance += n;
        }
        return new Hours(worked, allowance, worked + allowance, BASE_MINUTES, worked + allowance - BASE_MINUTES);
    }

    private static int minuteOf(LocalDateTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    private static DayPunch dayPunch(MirrorPunchRow p) {
        return new DayPunch(
                p.id(), p.punchTime(), p.activity(), p.type(), p.justificationId(), p.deleted(), p.rollover());
    }

    private static DayAllowance dayAllowance(MirrorAllowanceRow a) {
        return new DayAllowance(a.id(), a.justificationId(), a.date(), a.total(), a.reason());
    }
}

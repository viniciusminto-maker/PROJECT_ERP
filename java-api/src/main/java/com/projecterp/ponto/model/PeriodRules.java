package com.projecterp.ponto.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/*
 * Period rules of the point modules (timesheet grid, closure, routines, reports), pure Java:
 *   - a grid shows at most 62 days;
 *   - the next/previous period keeps its "shape" (whole month, or day X to day Y);
 *   - the default period is the company's (or the current month), moved forward until it reaches today.
 */
public final class PeriodRules {
    private PeriodRules() {}

    /** most days a grid (timesheet, time card, reports per employee) shows at once */
    public static final int MAX_GRID_DAYS = 62;

    /** how many times the default period may move forward to reach today */
    public static final int MAX_FORWARD_SHIFTS = 240;

    /** a period, both ends included */
    public record Period(LocalDate start, LocalDate end) {
        public long days() {
            return ChronoUnit.DAYS.between(start, end) + 1;
        }
    }

    /** the error message of a grid period, or null when it is fine (same texts as before) */
    public static String gridPeriodError(LocalDate start, LocalDate end) {
        if (start == null || end == null) return "Informe as datas inicial e final.";
        if (start.isAfter(end)) return "A data inicial não pode ser maior que a final.";
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days > MAX_GRID_DAYS)
            return "Período muito grande (" + days + " dias). Use até " + MAX_GRID_DAYS + " dias por vez.";
        return null;
    }

    /** next (direction 1) or previous (-1) period keeping the shape: whole month, or the same days of the month */
    public static Period shift(LocalDate start, LocalDate end, int direction) {
        boolean wholeMonth = start.getDayOfMonth() == 1 && end.getDayOfMonth() == end.lengthOfMonth();
        if (wholeMonth) {
            LocalDate n = start.withDayOfMonth(1).plusMonths(direction);
            return new Period(n, n.withDayOfMonth(n.lengthOfMonth()));
        }
        return new Period(moveMonths(start, direction), moveMonths(end, direction));
    }

    private static LocalDate moveMonths(LocalDate d, int k) {
        LocalDate x = d.withDayOfMonth(1).plusMonths(k);
        return x.withDayOfMonth(Math.min(d.getDayOfMonth(), x.lengthOfMonth()));
    }

    /** the company period (or the month of today when the company has none), moved forward until it reaches today */
    public static Period defaultPeriod(LocalDate companyStart, LocalDate companyEnd, LocalDate today) {
        LocalDate start = companyStart != null ? companyStart : today.withDayOfMonth(1);
        LocalDate end = companyEnd != null ? companyEnd : today.withDayOfMonth(today.lengthOfMonth());
        Period p = new Period(start, end);
        for (int i = 0; p.end().isBefore(today) && i < MAX_FORWARD_SHIFTS; i++) p = shift(p.start(), p.end(), 1);
        return p;
    }

    /** "HH:MM" of a number of minutes, without sign; null stays null */
    public static String hhmm(Number minutes) {
        if (minutes == null) return null;
        long a = Math.abs(Math.round(minutes.doubleValue()));
        return pad2(a / 60) + ":" + pad2(a % 60);
    }

    private static String pad2(long n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }
}

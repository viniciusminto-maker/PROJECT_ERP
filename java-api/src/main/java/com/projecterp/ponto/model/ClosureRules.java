package com.projecterp.ponto.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * Rules of the period closure, pure Java:
 *   - the chosen period against the open one (days skipped or redone, at most 400 days);
 *   - the closure log lines ("FECHAMENTO <company> dd/mm/yyyy A dd/mm/yyyy...; NOVO PERIODO dd/mm/yyyy A dd/mm/yyyy...");
 *   - the "natural" open period (the furthest one a closure reached);
 *   - hour bank balance "HH:MM" in minutes and the most frequent surplus event.
 */
public final class ClosureRules {
    private ClosureRules() {}

    /** a chosen period may have at most this many days between start and end (13 months) */
    public static final int MAX_CHOSEN_DAYS = 400;

    /** a gap between the open period and the chosen one: from, to (both included) and its days */
    public record Gap(LocalDate from, LocalDate to, long days) {}

    /** the chosen period; skip = days of the open period left behind; redo = days already closed done again */
    public record Chosen(LocalDate start, LocalDate end, Gap skip, Gap redo) {}

    /** a closure of the log: closed period, new open period, settled the hour bank, when */
    public record LogEntry(
            LocalDate start, LocalDate end, LocalDate newStart, LocalDate newEnd, boolean settled, LocalDateTime at) {}

    /** error of the chosen period, or null (same texts as before) */
    public static String chosenError(LocalDate start, LocalDate end) {
        if (start.isAfter(end)) return "A data inicial não pode ser maior que a final.";
        if (ChronoUnit.DAYS.between(start, end) > MAX_CHOSEN_DAYS) return "Período muito grande: use até 13 meses.";
        return null;
    }

    /** the chosen period (null ends = the open period's) against the open period */
    public static Chosen chosen(LocalDate openStart, LocalDate openEnd, LocalDate start, LocalDate end) {
        LocalDate s = start != null ? start : openStart;
        LocalDate e = end != null ? end : openEnd;
        Gap skip =
                s.isAfter(openStart) ? new Gap(openStart, s.minusDays(1), ChronoUnit.DAYS.between(openStart, s)) : null;
        Gap redo = s.isBefore(openStart)
                ? new Gap(s, openStart.minusDays(1), ChronoUnit.DAYS.between(s, openStart))
                : null;
        return new Chosen(s, e, skip, redo);
    }

    private static final String L = "[^\\n\\r\\u2028\\u2029]";
    private static final Pattern LOG_LINE =
            Pattern.compile("^FECHAMENTO (" + L + "+) (\\d\\d/\\d\\d/\\d{4}) A (\\d\\d/\\d\\d/\\d{4})" + L
                    + "*?; NOVO PERIODO (\\d\\d/\\d\\d/\\d{4}) A (\\d\\d/\\d\\d/\\d{4})(" + L + "*)\\z");

    /** the closure of a log line of this company; null when the line is of another company or not a closure */
    public static LogEntry parseLog(String observation, LocalDateTime at, String companyName) {
        Matcher m = LOG_LINE.matcher(observation == null ? "" : observation);
        if (!m.find() || !m.group(1).equals(companyName)) return null;
        return new LogEntry(
                fromBr(m.group(2)),
                fromBr(m.group(3)),
                fromBr(m.group(4)),
                fromBr(m.group(5)),
                m.group(6).contains("QUITACAO BH"),
                at);
    }

    private static LocalDate fromBr(String s) {
        String[] p = s.split("/");
        return LocalDate.of(Integer.parseInt(p[2]), Integer.parseInt(p[1]), Integer.parseInt(p[0]));
    }

    /** the natural open period: the open one, or the furthest new period of the log */
    public static PeriodRules.Period natural(LocalDate openStart, LocalDate openEnd, List<LogEntry> log) {
        PeriodRules.Period nat = new PeriodRules.Period(openStart, openEnd);
        for (LogEntry l : log)
            if (l.newStart().isAfter(nat.start())) nat = new PeriodRules.Period(l.newStart(), l.newEnd());
        return nat;
    }

    private static final Pattern BALANCE = Pattern.compile("^(-?)(\\d+):(\\d{2})\\z");

    /** "HH:MM" or "-HH:MM" in minutes; anything else = 0 */
    public static long minutes(String balance) {
        Matcher m = BALANCE.matcher(balance == null ? "" : balance.trim());
        if (!m.find()) return 0;
        long v = Long.parseLong(m.group(2)) * 60 + Long.parseLong(m.group(3));
        return m.group(1).isEmpty() ? v : -v;
    }

    /** the most frequent value (null and 0 ignored); a tie keeps the first one seen; null when none */
    public static Integer mode(List<Integer> values) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (Integer v : values) if (v != null && v != 0) counts.merge(v, 1, Integer::sum);
        Integer best = null;
        int max = 0;
        for (Map.Entry<Integer, Integer> e : counts.entrySet())
            if (e.getValue() > max) {
                best = e.getKey();
                max = e.getValue();
            }
        return best;
    }
}

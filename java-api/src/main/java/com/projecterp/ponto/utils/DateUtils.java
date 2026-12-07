package com.projecterp.ponto.utils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * The one date helper of the API (review #7, item 9; review items 13 and 26): ISO "yyyy-mm-dd", Brazilian
 * "dd/mm/yyyy", today and day counts. Business dates use Constants.ZONE (America/Sao_Paulo).
 */
public final class DateUtils {
    private DateUtils() {}

    public static final long DAY_MS = Constants.DAY_MS;

    private static final Pattern ISO_DATE_START = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern ISO_DATE = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}\\z");
    private static final Pattern BR_DATE = Pattern.compile("^(\\d{2})/(\\d{2})/(\\d{4})\\z");
    private static final DateTimeFormatter BR_DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    /** today in the business zone, "yyyy-mm-dd" */
    public static String today() {
        return iso(todayDate());
    }

    public static LocalDate todayDate() {
        return LocalDate.now(Constants.ZONE);
    }

    /** "yyyy-mm-dd" (a year below 1000 without padding, as the old copies wrote it); null stays null */
    public static String iso(LocalDate d) {
        if (d == null) return null;
        return d.getYear() + "-" + pad2(d.getMonthValue()) + "-" + pad2(d.getDayOfMonth());
    }

    /** the date part of a local date-time, "yyyy-mm-dd" */
    public static String iso(LocalDateTime d) {
        return d == null ? null : iso(d.toLocalDate());
    }

    /** the date of an instant in the business zone, "yyyy-mm-dd" */
    public static String iso(Instant i) {
        return i == null ? null : iso(LocalDate.ofInstant(i, Constants.ZONE));
    }

    /** "dd/mm/yyyy"; null becomes "" */
    public static String br(LocalDate d) {
        return d == null ? "" : pad2(d.getDayOfMonth()) + "/" + pad2(d.getMonthValue()) + "/" + d.getYear();
    }

    /** "dd/mm/yyyy hh:mm:ss"; null becomes "" */
    public static String brDateTime(LocalDateTime t) {
        return t == null ? "" : BR_DATE_TIME.format(t);
    }

    /**
     * "yyyy-mm-dd" -> "dd/mm/yyyy" by reversing the parts split on '-' (as every old copy did: "2026-11" -> "11/2026");
     * null or "" become "".
     */
    public static String isoToBr(String iso) {
        if (iso == null || iso.isEmpty()) return "";
        String[] p = iso.split("-", -1);
        StringBuilder sb = new StringBuilder(iso.length());
        for (int i = p.length - 1; i >= 0; i--) {
            sb.append(p[i]);
            if (i > 0) sb.append('/');
        }
        return sb.toString();
    }

    /** true when the text starts with "yyyy-mm-dd" (only the shape: "2026-02-30T10:00" too) */
    public static boolean startsWithIsoDate(String s) {
        return s != null && ISO_DATE_START.matcher(s).find();
    }

    /** exactly "yyyy-mm-dd" (four-digit year, nothing before or after) of a real day */
    public static boolean isIsoDate(String s) {
        return parseIsoOrNull(s) != null;
    }

    /** the day of an exact "yyyy-mm-dd"; null when null, empty, of another shape or not a real day (2026-02-30) */
    public static LocalDate parseIsoOrNull(String s) {
        if (s == null || !ISO_DATE.matcher(s).find()) return null;
        try {
            return LocalDate.parse(s);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    /** parseIsoOrNull, throwing the given error (a BusinessException with the screen message) instead of null */
    public static LocalDate parseIsoOrThrow(String s, Supplier<? extends RuntimeException> error) {
        LocalDate d = parseIsoOrNull(s);
        if (d == null) throw error.get();
        return d;
    }

    /** the day of an exact "dd/mm/yyyy"; null when null, empty, of another shape or not a real day */
    public static LocalDate parseBrOrNull(String s) {
        Matcher m = BR_DATE.matcher(s == null ? "" : s);
        return m.find() ? parseIsoOrNull(m.group(3) + "-" + m.group(2) + "-" + m.group(1)) : null;
    }

    /** whole days from a to b (b - a) */
    public static long daysBetween(LocalDate a, LocalDate b) {
        return ChronoUnit.DAYS.between(a, b);
    }

    /** two digits, zero on the left */
    public static String pad2(int n) {
        return n >= 0 && n < 10 ? "0" + n : String.valueOf(n);
    }
}

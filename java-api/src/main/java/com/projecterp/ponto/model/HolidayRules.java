package com.projecterp.ponto.model;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/*
 * Holiday rules of the calendars (pure Java, no database): text normalization, the 21-character description, the
 * movable holidays (Easter, Meeus/Jones/Butcher) and the national/state lists the system knows. Same results as the
 * legacy CalendarsService (texts the user sees stay in PT-BR).
 */
public final class HolidayRules {
    private HolidayRules() {}

    /** the description column of hs_tb_01131 has at most 21 characters */
    public static final int DESCRIPTION_MAX = 21;

    /** the calendar name is cut at 50 characters (hs_tb_01130) */
    public static final int CALENDAR_NAME_MAX = 50;

    /** the year a yearly holiday is stored in ("2000-12-25") */
    public static final String YEARLY_PREFIX = "2000";

    /** the spaces PlainText.trimSpaces trims at the edges; here to turn each run inside a text into one space */
    private static final String UNICODE_SPACE =
            "[\\t\\n\\u000B\\f\\r \\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000\\uFEFF]";

    private static final Pattern SPACES = Pattern.compile(UNICODE_SPACE + "+");
    private static final Pattern DIACRITICS = Pattern.compile("[\\u0300-\\u036f]");
    private static final Pattern MOVABLE = Pattern.compile("SEXTA.FEIRA SANTA|PAIXAO|CARNAVAL|CORPUS|PASCOA|CINZAS");

    /** national fixed holidays ("mm-dd", description) */
    public static final List<String[]> NATIONAL = List.of(
            new String[] {"01-01", "CONFRAT. UNIVERSAL"},
            new String[] {"04-21", "TIRADENTES"},
            new String[] {"05-01", "DIA DO TRABALHO"},
            new String[] {"09-07", "INDEPENDÊNCIA"},
            new String[] {"10-12", "N.S. APARECIDA"},
            new String[] {"11-02", "FINADOS"},
            new String[] {"11-15", "PROCL. DA REPÚBLICA"},
            new String[] {"11-20", "CONSCIÊNCIA NEGRA"},
            new String[] {"12-25", "NATAL"});

    /** days ("mm-dd") of the state holidays the system knows (the same initial load as db/base/V6) */
    public static final Map<String, List<String>> STATE_DAYS = new LinkedHashMap<>();

    static {
        STATE_DAYS.put("AC", List.of("01-23", "06-15", "09-05", "11-17"));
        STATE_DAYS.put("AL", List.of("06-24", "06-29", "09-16"));
        STATE_DAYS.put("AP", List.of("03-19", "09-13"));
        STATE_DAYS.put("AM", List.of("09-05"));
        STATE_DAYS.put("BA", List.of("07-02"));
        STATE_DAYS.put("CE", List.of("03-19", "03-25"));
        STATE_DAYS.put("DF", List.of("11-30"));
        STATE_DAYS.put("MA", List.of("07-28"));
        STATE_DAYS.put("MS", List.of("10-11"));
        STATE_DAYS.put("PA", List.of("08-15"));
        STATE_DAYS.put("PB", List.of("08-05"));
        STATE_DAYS.put("PE", List.of("03-06"));
        STATE_DAYS.put("PI", List.of("10-19"));
        STATE_DAYS.put("PR", List.of("12-19"));
        STATE_DAYS.put("RJ", List.of("04-23"));
        STATE_DAYS.put("RN", List.of("10-03"));
        STATE_DAYS.put("RO", List.of("01-04", "06-18"));
        STATE_DAYS.put("RR", List.of("10-05"));
        STATE_DAYS.put("RS", List.of("09-20"));
        STATE_DAYS.put("SE", List.of("07-08"));
        STATE_DAYS.put("SP", List.of("07-09"));
        STATE_DAYS.put("TO", List.of("10-05"));
    }

    /** NFD without accents, uppercase, one space between words, trimmed (to compare names) */
    public static String normalize(String s) {
        String t = DIACRITICS
                .matcher(Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD))
                .replaceAll("");
        return PlainText.trimSpacesOrEmpty(
                SPACES.matcher(t.toUpperCase(Locale.ROOT)).replaceAll(" "));
    }

    /** the stored description: uppercase, common words abbreviated, at most 21 characters */
    public static String abbreviate(String s) {
        String x = SPACES.matcher(PlainText.trimSpacesOrEmpty(s).toUpperCase(Locale.ROOT))
                .replaceAll(" ")
                .replace("NOSSA SENHORA", "N.S.")
                .replaceAll("ANIVERS[AÁ]RIO", "ANIV.")
                .replaceAll("EMANCIPA[CÇ][AÃ]O POL[IÍ]TICA", "EMANCIP.")
                .replaceAll("INDEPEND[EÊ]NCIA", "INDEP.")
                .replaceAll("REVOLU[CÇ][AÃ]O", "REV.")
                .replaceAll("CRIA[CÇ][AÃ]O", "CRIAÇÃO");
        return PlainText.trimSpacesOrEmpty(x.length() > DESCRIPTION_MAX ? x.substring(0, DESCRIPTION_MAX) : x);
    }

    /** the calendar name as stored: trimmed, uppercase, at most 50 characters */
    public static String calendarName(String s) {
        String x = PlainText.trimSpacesOrEmpty(s).toUpperCase(Locale.ROOT);
        return x.length() > CALENDAR_NAME_MAX ? x.substring(0, CALENDAR_NAME_MAX) : x;
    }

    /** the date changes every year (Easter-based): it cannot be "repeats yearly" */
    public static boolean isMovable(String description) {
        return MOVABLE.matcher(normalize(description)).find();
    }

    /** Easter Sunday (Meeus/Jones/Butcher) */
    public static LocalDate easter(int year) {
        int a = year % 19, b = year / 100, c = year % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int month = (h + l - 7 * m + 114) / 31, day = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(year, month, day);
    }

    /** Good Friday and, with carnival, Carnival Monday and Tuesday of the year ("yyyy-mm-dd", description) */
    public static List<String[]> movableHolidays(int year, boolean carnival) {
        LocalDate p = easter(year);
        List<String[]> l = new ArrayList<>();
        l.add(new String[] {p.minusDays(2).toString(), "SEXTA-FEIRA SANTA"});
        if (carnival) {
            l.add(new String[] {p.minusDays(48).toString(), "CARNAVAL (SEGUNDA)"});
            l.add(new String[] {p.minusDays(47).toString(), "CARNAVAL (TERÇA)"});
        }
        return l;
    }
}

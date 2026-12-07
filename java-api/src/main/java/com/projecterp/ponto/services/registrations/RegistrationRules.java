package com.projecterp.ponto.services.registrations;

import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.utils.DateUtils;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * Shared rules of the registrations (companies, schedules, overtime tables, parameters): times "HH:MM" <-> minutes,
 * trimmed texts, the CNPJ check (numeric and alphanumeric) and the refusal with the fields the screen highlights.
 */
final class RegistrationRules {
    private RegistrationRules() {}

    /** the largest time of a day field (23:59) */
    static final int DAY_MAX = 1439;

    /** "99:59" in the overtime tables */
    static final int OVERTIME_MAX = 5999;

    /** "99999:59" in the hour bank */
    static final int HOUR_BANK_MAX = 5_999_999;

    /** a week in minutes (weekly hours) */
    static final int WEEK_MAX = 10_080;

    private static final Pattern HHMM = Pattern.compile("^(\\d{1,5}):([0-5]\\d)\\z");
    private static final Pattern MINUTES = Pattern.compile("^\\d{1,9}\\z");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}");

    /** a business rule refused (422) with the fields to highlight (details.fields) */
    static BusinessException invalid(String message, String... fields) {
        return new BusinessException(message, "BUSINESS_RULE", Map.of("fields", List.of(fields)));
    }

    /** an optional time of a day (up to 23:59) */
    static Integer minutes(String value, String caption, String field) {
        return minutes(value, caption, field, false, DAY_MAX);
    }

    /**
     * "HH:MM" (or whole minutes) -> minutes; empty or "__:__" = null (or "Informe <caption>." when mandatory). Above max
     * or in another format: refused with the caption.
     */
    static Integer minutes(String value, String caption, String field, boolean mandatory, int max) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty() || v.equals("__:__")) {
            if (mandatory) throw invalid("Informe " + caption + ".", field);
            return null;
        }
        if (MINUTES.matcher(v).matches()) {
            long n = Long.parseLong(v);
            if (n > max) throw invalid(caption + ": valor fora do permitido.", field);
            return (int) n;
        }
        Matcher m = HHMM.matcher(v);
        if (!m.find()) throw invalid(caption + ": use o formato HH:MM (ex.: 08:00).", field);
        long t = Long.parseLong(m.group(1)) * 60 + Long.parseLong(m.group(2));
        if (t > max) throw invalid(caption + ": valor acima do permitido.", field);
        return (int) t;
    }

    /** minutes -> "HH:MM" (hours with at least 2 digits); null -> "" */
    static String hhmm(Integer minutes) {
        if (minutes == null) return "";
        return DateUtils.pad2(Math.floorDiv(minutes, 60)) + ":" + DateUtils.pad2(Math.floorMod(minutes, 60));
    }

    /** trimmed text cut to n characters; empty -> null */
    static String text(String value, int n) {
        String s = value == null ? "" : value.trim();
        if (s.isEmpty()) return null;
        return s.length() > n ? s.substring(0, n) : s;
    }

    /** only the digits ("" for null) */
    static String digits(String value) {
        return value == null ? "" : value.replaceAll("[^0-9]", "");
    }

    /** CNPJ without mask: uppercase letters and digits (the alphanumeric CNPJ from 07/2026) */
    static String cnpjChars(String value) {
        return value == null ? "" : value.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-Z]", "");
    }

    /** text without accents, uppercase (to compare event names) */
    static String normalize(String value) {
        String s = value == null ? "" : value;
        return DIACRITICS
                .matcher(Normalizer.normalize(s, Normalizer.Form.NFD))
                .replaceAll("")
                .toUpperCase(Locale.ROOT);
    }

    /**
     * Numeric or ALPHANUMERIC CNPJ (IN RFB 2.229/2024, from 07/2026): 12 positions 0-9/A-Z + 2 check digits; each
     * character is worth (ASCII code - 48), so digits keep their own value.
     */
    static boolean isValidCnpj(String value) {
        String c = cnpjChars(value);
        if (!c.matches("[0-9A-Z]{12}\\d{2}") || c.matches("(\\d)\\1+")) return false;
        return checkDigit(c, 12) == c.charAt(12) - '0' && checkDigit(c, 13) == c.charAt(13) - '0';
    }

    private static int checkDigit(String c, int n) {
        int s = 0;
        int p = n - 7;
        for (int i = 0; i < n; i++) {
            s += (c.charAt(i) - '0') * p--;
            if (p < 2) p = 9;
        }
        int r = s % 11;
        return r < 2 ? 0 : 11 - r;
    }

    static String formatCnpj(String c) {
        return c.length() == 14
                ? c.substring(0, 2) + "." + c.substring(2, 5) + "." + c.substring(5, 8) + "/" + c.substring(8, 12) + "-"
                        + c.substring(12)
                : c;
    }

    static String formatCpf(String c) {
        return c.length() == 11
                ? c.substring(0, 3) + "." + c.substring(3, 6) + "." + c.substring(6, 9) + "-" + c.substring(9)
                : c;
    }

    /** a code typed in a registration: a whole number greater than zero */
    static boolean validCode(Integer code) {
        return code != null && code >= 1;
    }
}

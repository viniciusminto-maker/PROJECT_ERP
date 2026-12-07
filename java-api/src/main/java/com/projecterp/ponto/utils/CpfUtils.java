package com.projecterp.ponto.utils;

/*
 * CPF rules in one place (review #7, item 14).
 *   - isValid: THE validation (11 digits, not all equal, both check digits). Used wherever a CPF is typed or accepted.
 *   - isUsableKey: not a validation: tells whether a stored value can link the records of the same person (last 11
 *     digits, not all equal). Kept apart on purpose: Saturno data carries CPFs with wrong check digits and their links
 *     must keep working (FaceService/ClockingQueryService used it like this before).
 */
public final class CpfUtils {
    private CpfUtils() {}

    /** only the digits ("" for null) */
    public static String digits(Object v) {
        return v == null ? "" : String.valueOf(v).replaceAll("[^0-9]", "");
    }

    /** the last 11 digits (a 12-digit link number keeps its CPF part) */
    public static String last11(Object v) {
        String d = digits(v);
        return d.length() > 11 ? d.substring(d.length() - 11) : d;
    }

    public static boolean isValid(Object value) {
        String c = digits(value);
        if (c.length() != 11 || c.matches("(\\d)\\1+")) return false;
        for (int n : new int[] {9, 10}) {
            int s = 0;
            for (int i = 0; i < n; i++) s += (c.charAt(i) - '0') * (n + 1 - i);
            if (((s * 10) % 11) % 10 != c.charAt(n) - '0') return false;
        }
        return true;
    }

    /** see the class comment: identification key, not validation */
    public static boolean isUsableKey(Object value) {
        String d = last11(value);
        return d.length() == 11 && !d.matches("^(\\d)\\1+$");
    }

    /** the double-link number: the 12th digit (on the left) of a 12-digit value; "" otherwise */
    public static String linkNumber(Object value) {
        String d = digits(value);
        return d.length() == 12 ? d.substring(0, 1) : "";
    }

    /** the scrambled code of a CPF the app checks without keeping the CPF itself (sha256 of "projecterp-cpf:" + value) */
    public static String hash(String value) {
        return HashUtils.sha256Hex("projecterp-cpf:" + value);
    }

    /** "***.456.789-**" from the last 11 digits; "" when there are fewer */
    public static String mask(Object value) {
        String d = last11(value);
        return d.length() == 11 ? "***." + d.substring(3, 6) + "." + d.substring(6, 9) + "-**" : "";
    }
}

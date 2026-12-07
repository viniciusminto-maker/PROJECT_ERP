package com.projecterp.ponto.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/*
 * The text primitives the pure-Java model also needs (the model may only depend on java.., see ArchitectureTest), in
 * one place: the Unicode trim (it was PpeRules.jsTrim, HolidayRules.trim and TextUtils.trimSpaces), truncation and the
 * fixed-decimals text. The services reach them through utils.TextUtils.
 */
public final class PlainText {
    private PlainText() {}

    /**
     * Trims the edges as the panel and the API always did: every Unicode space (NBSP of text pasted from Word, BOM,
     * line separators), not only the ASCII ones String.strip handles, and never the control characters U+001C..U+001F
     * that String.strip removes; null stays null.
     */
    public static String trimSpaces(String s) {
        if (s == null) return null;
        int a = 0;
        int b = s.length();
        while (a < b && isSpace(s.charAt(a))) a++;
        while (b > a && isSpace(s.charAt(b - 1))) b--;
        return s.substring(a, b);
    }

    private static boolean isSpace(char c) {
        return c == '\t'
                || c == '\n'
                || c == '\r'
                || c == '\u000B'
                || c == '\f'
                || c == '﻿'
                || c == ' '
                || c == ' '
                || Character.getType(c) == Character.SPACE_SEPARATOR;
    }

    /** trimSpaces, with null as "" */
    public static String trimSpacesOrEmpty(String s) {
        return s == null ? "" : trimSpaces(s);
    }

    /** at most max characters (UTF-16 units, as String.length counts them); null stays null */
    public static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    /** String.trim (ASCII controls and space only) and then truncate; null becomes "" */
    public static String trimTo(String s, int max) {
        return truncate(s == null ? "" : s.trim(), max);
    }

    /**
     * x with exactly digits decimals, rounded half up over the exact binary value of the double (BigDecimal.setScale),
     * the minus sign kept when a negative number rounds to zero ("-0.00000"). The text of the stored PPE geolocation.
     */
    public static String fixedDecimals(double x, int digits) {
        String s = new BigDecimal(Math.abs(x))
                .setScale(digits, RoundingMode.HALF_UP)
                .toPlainString();
        return x < 0 ? "-" + s : s;
    }
}

package com.projecterp.ponto.utils;

import com.projecterp.ponto.model.PlainText;
import java.util.function.BiConsumer;

/*
 * Text helpers shared by the services (review items 13 and 26): joining, trimming, truncating, CSV fields and the
 * number texts of stored values.
 */
public final class TextUtils {
    private TextUtils() {}

    /** escreve cada item com each, pondo sep entre um item e o seguinte (nada antes do primeiro nem depois do último) */
    public static <T> StringBuilder appendJoined(
            StringBuilder sb, Iterable<T> items, CharSequence sep, BiConsumer<StringBuilder, T> each) {
        boolean first = true;
        for (T x : items) {
            if (!first) sb.append(sep);
            first = false;
            each.accept(sb, x);
        }
        return sb;
    }

    /** appendJoined com um caractere como separador */
    public static <T> StringBuilder appendJoined(
            StringBuilder sb, Iterable<T> items, char sep, BiConsumer<StringBuilder, T> each) {
        boolean first = true;
        for (T x : items) {
            if (!first) sb.append(sep);
            first = false;
            each.accept(sb, x);
        }
        return sb;
    }

    /**
     * Trims every Unicode space at the edges (NBSP of text pasted from Word, BOM, line separators), never the controls
     * U+001C..U+001F that String.strip removes; null stays null. Implemented in model.PlainText (the model uses it too).
     */
    public static String trimSpaces(String s) {
        return PlainText.trimSpaces(s);
    }

    /** trimSpaces, with null as "" */
    public static String trimSpacesOrEmpty(String s) {
        return PlainText.trimSpacesOrEmpty(s);
    }

    /** at most max characters (UTF-16 units, as String.length counts them); null stays null */
    public static String truncate(String s, int max) {
        return PlainText.truncate(s, max);
    }

    /** String.trim (ASCII controls and space only) and then truncate; null becomes "" */
    public static String trimTo(String s, int max) {
        return PlainText.trimTo(s, max);
    }

    /**
     * A CSV field separated by ';': quoted (with "" for ") only when it has ';', '"' or a line feed; null as "".
     * Used by the exports opened in Excel (documents batch, locations, payroll).
     */
    public static String csvField(String s) {
        String v = s == null ? "" : s;
        return v.indexOf(';') >= 0 || v.indexOf('"') >= 0 || v.indexOf('\n') >= 0
                ? "\"" + v.replace("\"", "\"\"") + "\""
                : v;
    }

    /** a CSV field always quoted, on one line (CR and LF become spaces); null as "" */
    public static String csvQuotedOneLine(String s) {
        String v = s == null ? "" : s;
        return "\"" + v.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\"";
    }

    /**
     * x with exactly digits decimals, half up over the exact binary value of the double (BigDecimal.setScale), the
     * minus sign kept when a negative number rounds to zero ("-0.00000"). Implemented in model.PlainText.
     */
    public static String fixedDecimals(double x, int digits) {
        return PlainText.fixedDecimals(x, digits);
    }

    /**
     * A number written with the shortest digits that read back as the same double (3, 0.25, 0.0000015, 1e-7, 1e+21;
     * NaN, Infinity). FROZEN: it is the number text already stored in the face descriptors (FaceUtils.toJson) and in the
     * change log (ChangeLogFormat), which Double.toString or Jackson would write differently ("1.0E-7", "3.0");
     * TextUtilsTest pins it.
     */
    public static String shortestNumber(double d) {
        if (Double.isNaN(d)) return "NaN";
        if (d == 0) return "0";
        if (Double.isInfinite(d)) return d > 0 ? "Infinity" : "-Infinity";
        String sign = d < 0 ? "-" : "";
        String r = Double.toString(Math.abs(d));
        int exponent = 0;
        int e = r.indexOf('E');
        if (e >= 0) {
            exponent = Integer.parseInt(r.substring(e + 1));
            r = r.substring(0, e);
        }
        int dot = r.indexOf('.');
        String digits = dot >= 0 ? r.substring(0, dot) + r.substring(dot + 1) : r;
        int dotPos = dot >= 0 ? dot : r.length();
        int zeros = 0;
        while (zeros < digits.length() - 1 && digits.charAt(zeros) == '0') zeros++;
        digits = digits.substring(zeros);
        int n = dotPos - zeros + exponent; // value = 0.digits x 10^n
        int end = digits.length();
        while (end > 1 && digits.charAt(end - 1) == '0') end--;
        digits = digits.substring(0, end);
        int k = digits.length();
        StringBuilder sb = new StringBuilder(sign);
        if (k <= n && n <= 21) {
            sb.append(digits);
            sb.append("0".repeat(n - k));
        } else if (0 < n && n <= 21) sb.append(digits, 0, n).append('.').append(digits, n, k);
        else if (-6 < n && n <= 0) sb.append("0.").append("0".repeat(-n)).append(digits);
        else {
            sb.append(digits.charAt(0));
            if (k > 1) sb.append('.').append(digits, 1, k);
            sb.append('e').append(n - 1 >= 0 ? "+" : "-").append(Math.abs(n - 1));
        }
        return sb.toString();
    }
}

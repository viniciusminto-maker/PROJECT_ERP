package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/*
 * How the values of a sheet are read and written: codes as text ("101.0" -> "101"), Sim/Não, numbers with comma, dates
 * dd/mm/aaaa <-> aaaa-mm-dd, the lookups of a registration by its code and the types of the request DTOs. The messages
 * are the ones the user sees.
 */
public final class SheetValues {
    private SheetValues() {}

    private static final Pattern BR_DATE = Pattern.compile("^(\\d{1,2})/(\\d{1,2})/(\\d{4})$");
    private static final Pattern YES = Pattern.compile("sim|s|true|verdadeiro|1|x|yes");
    private static final Pattern NO = Pattern.compile("nao|n|false|falso|0|no");

    /** lower case, no accents, only letters, digits and % (headers and keys are compared in this form) */
    public static String norm(Object s) {
        String t = Normalizer.normalize(s == null ? "" : String.valueOf(s), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return t.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9%]+", " ").trim();
    }

    /** a code as text: 101.0 -> "101"; null -> "" */
    public static String code(Object v) {
        if (v == null) return "";
        if (v instanceof Number n) {
            double d = n.doubleValue();
            return d == Math.rint(d) && !Double.isInfinite(d) ? Long.toString((long) d) : n.toString();
        }
        String s = String.valueOf(v).trim();
        return s.matches("-?\\d+\\.0+") ? s.substring(0, s.indexOf('.')) : s;
    }

    /** Sim/Não of the sheet; empty = null */
    public static Boolean yesNo(String s) {
        String n = norm(s);
        if (n.isEmpty()) return null;
        if (YES.matcher(n).matches()) return true;
        if (NO.matcher(n).matches()) return false;
        throw new SheetException("Use Sim ou Não (veio \"" + s + "\").");
    }

    /** true/false -> Sim/Não; null -> "" */
    public static String yesNoText(Object b) {
        if (b == null) return "";
        return Boolean.TRUE.equals(b) || b instanceof Number n && n.doubleValue() != 0 ? "Sim" : "Não";
    }

    /** a number of the sheet (1.234,5 or 1234.5); empty = null */
    public static Double number(String s, String caption) {
        if (s.isEmpty()) return null;
        String t = s.replace(" ", "");
        if (t.contains(",")) t = t.replace(".", "").replace(',', '.');
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            throw new SheetException(caption + ": número inválido (\"" + s + "\").");
        }
    }

    private static final Pattern PLAIN_NUMBER =
            Pattern.compile("^[+-]?(Infinity|(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?)$");
    private static final Pattern LEADING_INTEGER = Pattern.compile("^\\s*([+-]?\\d+)");

    /**
     * A number written as the registration always read it when the sheet sent the text as it was: only a plain number
     * ("1234.56", "1e3"); a decimal comma or anything else is no number (null), and the value is stored empty.
     */
    public static Double plainNumber(String s) {
        String t = TextUtils.trimSpaces(s);
        if (t == null || t.isEmpty() || !PLAIN_NUMBER.matcher(t).matches()) return null;
        double d = t.endsWith("Infinity") ? Double.NaN : Double.parseDouble(t);
        return Double.isFinite(d) ? d : null;
    }

    /** the whole number at the start of the text ("2", "2,5" -> 2, "3a" -> 3); null when it does not start with one */
    public static Integer leadingInteger(String s) {
        Matcher m = LEADING_INTEGER.matcher(s == null ? "" : s);
        if (!m.find()) return null;
        try {
            return Integer.valueOf(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** a filled Yes/No column of a registration that always took any filled text as "yes" (even "Não") */
    public static Boolean filled(String s) {
        return s == null || s.isEmpty() ? null : Boolean.TRUE;
    }

    /** a date of the sheet (dd/mm/aaaa or aaaa-mm-dd...) -> aaaa-mm-dd; empty = null */
    public static String isoDate(String s, String caption) {
        if (s.isEmpty()) return null;
        if (s.matches("^\\d{4}-\\d{2}-\\d{2}.*")) return s.substring(0, 10);
        Matcher m = BR_DATE.matcher(s);
        if (m.find())
            return m.group(3) + "-" + DateUtils.pad2(Integer.parseInt(m.group(2))) + "-"
                    + DateUtils.pad2(Integer.parseInt(m.group(1)));
        throw new SheetException(caption + ": data inválida (\"" + s + "\"), use dd/mm/aaaa.");
    }

    /** aaaa-mm-dd... -> dd/mm/aaaa (anything else as it is) */
    public static String brDate(Object iso) {
        String s = iso == null ? "" : String.valueOf(iso);
        return DateUtils.startsWithIsoDate(s) ? DateUtils.isoToBr(s.substring(0, 10)) : s;
    }

    /** the id of the record with this code in a list (its code and id read by the accessors given) */
    public static <T, I> I idByCode(List<T> list, Function<T, ?> code, Function<T, I> id, String text, String caption) {
        if (text.isEmpty()) return null;
        for (T t : list) if (code(code.apply(t)).equalsIgnoreCase(text)) return id.apply(t);
        throw new SheetException(caption + " de código " + text + " não está cadastrado(a).");
    }

    /** the code of the record with this id in a list ("" when none) */
    public static <T> String codeById(List<T> list, Function<T, ?> id, Function<T, ?> code, Object wanted) {
        if (wanted == null) return "";
        for (T t : list) if (sameId(id.apply(t), wanted)) return code(code.apply(t));
        return "";
    }

    public static boolean sameId(Object a, Object b) {
        if (a instanceof Number x && b instanceof Number y) return x.longValue() == y.longValue();
        return a != null && a.equals(b);
    }

    /** the short code of the sheet for a value of the API (reverse of the map) */
    public static String sheetCode(Map<String, String> sheetToApi, Object apiValue) {
        for (Map.Entry<String, String> e : sheetToApi.entrySet())
            if (e.getValue().equals(apiValue)) return e.getKey();
        return apiValue == null ? "" : String.valueOf(apiValue);
    }

    /** the normalized keys of a list (to say "create" or "update" before importing) */
    public static <T> Set<String> keys(List<T> list, Function<T, ?> key) {
        Set<String> s = new HashSet<>();
        for (T t : list) s.add(norm(code(key.apply(t))));
        return s;
    }

    /** every listed column must be filled */
    public static void require(Row r, Column... columns) {
        for (Column c : columns) if (!r.has(c.field())) throw new SheetException("Preencha \"" + c.title() + "\".");
    }

    public static <T> T find(List<T> list, Predicate<T> p) {
        for (T t : list) if (p.test(t)) return t;
        return null;
    }

    /* ---------------- the types of the request DTOs ---------------- */

    /*
     * The values a row reads become the fields of the request DTO with the rules the JSON body has always had (the import
     * used to send them through Jackson): a whole number is read from the text ("+7", "012"; "null" = null), a decimal
     * number is cut to its whole part (7.9 -> 7, -5.9 -> -5, NaN -> 0), a date must exist (2031-02-30 does not). What
     * does not fit is the generic "Requisição inválida.", as the route answers a body it cannot read.
     */
    public static final String INVALID_REQUEST = "Requisição inválida.";

    private static final double MIN_INT = Integer.MIN_VALUE;
    private static final double MAX_INT = Integer.MAX_VALUE;

    /** a whole number from text: trimmed; empty or "null" = null; anything but an int is an invalid request */
    public static Integer integer(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty() || t.equals("null")) return null;
        try {
            return Integer.valueOf(t);
        } catch (NumberFormatException e) {
            throw new SheetException(INVALID_REQUEST);
        }
    }

    /** a whole number from a decimal: its whole part (NaN = 0); infinite or beyond an int is an invalid request */
    public static Integer integer(Double d) {
        if (d == null) return null;
        if (Double.isInfinite(d) || d < MIN_INT || d > MAX_INT) throw new SheetException(INVALID_REQUEST);
        return (int) d.doubleValue();
    }

    /** an exact decimal (1.5 -> 1.5, 1000.0 -> 1000.0); NaN or infinite is an invalid request */
    public static BigDecimal decimal(Double d) {
        if (d == null) return null;
        if (d.isNaN() || d.isInfinite()) throw new SheetException(INVALID_REQUEST);
        return BigDecimal.valueOf(d);
    }

    /** a date aaaa-mm-dd (as isoDate gives it) that must exist; null stays null */
    public static LocalDate date(String iso) {
        if (iso == null) return null;
        try {
            return LocalDate.parse(iso);
        } catch (DateTimeParseException e) {
            throw new SheetException(INVALID_REQUEST);
        }
    }

    /** a field of the registered record, or null when there is none (a new record) */
    public static <T, R> R get(T current, Function<T, R> field) {
        return current == null ? null : field.apply(current);
    }

    /** a decimal in a text field of the DTO (220.0 -> "220.0"); null stays null */
    public static String text(Double d) {
        return d == null ? null : String.valueOf(d);
    }
}

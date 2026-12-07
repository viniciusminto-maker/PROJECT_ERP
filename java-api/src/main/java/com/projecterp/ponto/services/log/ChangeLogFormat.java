package com.projecterp.ponto.services.log;

import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/*
 * The texts the change log STORES: a field value before/after ("Mon Nov 23 2026 10:00:00 GMT-0300 (Horário de
 * Brasília)", 1.5, 1e-7) and the JSON of the system log observation. FROZEN on purpose (review item 13): the rows already
 * written use these texts, the log screen shows old and new rows side by side and the field comparison and filters work
 * on them, so switching to ISO-8601 or to Jackson (which writes "1.0E-7", upper-case \\u001F and Java numbers as
 * numbers) would make the same value read differently depending on the row's age. ChangeLogFormatTest pins the output.
 */
final class ChangeLogFormat {
    private ChangeLogFormat() {}

    private static final DateTimeFormatter DATE_TEXT =
            DateTimeFormatter.ofPattern("EEE MMM dd yyyy HH:mm:ss", Locale.US);
    private static final DateTimeFormatter TIME_TEXT = DateTimeFormatter.ofPattern("HH:mm:ss[.SSSSSS]");

    /**
     * A column value as the log has always written it: numbers with the shortest digits (45, 1.5), numeric as stored,
     * dates and timestamps as "Mon Nov 23 2026 10:00:00 GMT-0300 (zone)" in the server zone, times as HH:mm:ss.
     */
    static String value(Object v) {
        if (v == null) return "";
        if (v instanceof String s) return s;
        if (v instanceof BigDecimal d) return d.toPlainString();
        if (v instanceof Double || v instanceof Float) return TextUtils.shortestNumber(((Number) v).doubleValue());
        if (v instanceof LocalDate d) return dateText(d.atStartOfDay(ZoneId.systemDefault()));
        if (v instanceof LocalDateTime d) return dateText(d.atZone(ZoneId.systemDefault()));
        if (v instanceof OffsetDateTime d) return dateText(d.atZoneSameInstant(ZoneId.systemDefault()));
        if (v instanceof LocalTime t)
            return t.format(TIME_TEXT).replaceFirst("\\.?0+$", "").replaceFirst(":(\\d\\d)$", ":$1");
        return String.valueOf(v);
    }

    private static String dateText(ZonedDateTime z) {
        String offset = z.getOffset().getId().equals("Z")
                ? "+0000"
                : z.getOffset().getId().replace(":", "");
        return z.format(DATE_TEXT) + " GMT" + offset + " ("
                + z.getZone().getDisplayName(TextStyle.FULL, Locale.getDefault()) + ")";
    }

    /**
     * JSON text as it has always gone into the system log observation: control characters as lower-case \\u00xx,
     * numbers with the shortest digits, a Java value that is not a map, list or JsonNode as a string
     */
    static String json(Object v) {
        StringBuilder sb = new StringBuilder();
        writeJson(sb, v);
        return sb.toString();
    }

    private static void writeJson(StringBuilder sb, Object v) {
        if (v == null || v instanceof JsonNode n && (n.isNull() || n.isMissingNode())) sb.append("null");
        else if (v instanceof JsonNode n && n.isString()) quote(sb, n.stringValue());
        else if (v instanceof JsonNode n && n.isBoolean()) sb.append(n.booleanValue());
        else if (v instanceof JsonNode n && n.isIntegralNumber()) sb.append(n.asString());
        else if (v instanceof JsonNode n && n.isNumber()) sb.append(TextUtils.shortestNumber(n.asDouble()));
        else if (v instanceof JsonNode n && n.isArray()) writeList(sb, new ArrayList<>(n.values()));
        else if (v instanceof JsonNode n) {
            Map<String, Object> m = new LinkedHashMap<>();
            for (Map.Entry<String, JsonNode> e : n.properties()) m.put(e.getKey(), e.getValue());
            writeMap(sb, m);
        } else if (v instanceof Map<?, ?> m) writeMap(sb, m);
        else if (v instanceof List<?> l) writeList(sb, l);
        else quote(sb, String.valueOf(v));
    }

    private static void writeMap(StringBuilder sb, Map<?, ?> m) {
        sb.append('{');
        boolean first = true;
        for (Map.Entry<?, ?> e : m.entrySet()) {
            if (!first) sb.append(',');
            first = false;
            quote(sb, String.valueOf(e.getKey()));
            sb.append(':');
            writeJson(sb, e.getValue());
        }
        sb.append('}');
    }

    private static void writeList(StringBuilder sb, List<?> l) {
        sb.append('[');
        for (int i = 0; i < l.size(); i++) {
            if (i > 0) sb.append(',');
            writeJson(sb, l.get(i));
        }
        sb.append(']');
    }

    private static void quote(StringBuilder sb, String s) {
        sb.append('"');
        for (char c : s.toCharArray())
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        sb.append('"');
    }
}

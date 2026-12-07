package com.projecterp.ponto.model;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

/*
 * Hash format v1 of the PPE terms and inventories: FROZEN. Do not change a single byte of what this class writes.
 *
 * The SHA-256 stored with every signed term and inventory (column hash of ppe_movements_api / ppe_inventories_api,
 * epi_mov_api / epi_inventario_api before the rename) covers the text built here, and those
 * hashes are legal evidence that is re-verified at any time; the text is the one the legacy JavaScript produced
 * (JSON.stringify of a literal object), so it is written by hand, field by field, in that order and with that escaping.
 * A "canonical Jackson" v2 would need a column saying which version each term was signed with, and the database has
 * none (db/base); until it has, v1 is the only format. LegacyHashFormatTest and PpeHashLegacyTest pin the output.
 */
public final class LegacyHashFormat {
    private LegacyHashFormat() {}

    private static final DateTimeFormatter UTC_MILLIS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    /**
     * The text the term hash covers: {"id":..,"tipo":..,"pessoa":..,"itens":[[material,quantity]...],"texto":..,
     * "agora":..}. items = {materialId, quantity} pairs.
     */
    public static String termHashContent(
            int id, String type, int personId, List<int[]> items, String text, Instant now) {
        return termHashContent(id, type, personId, items, text, now, false);
    }

    /**
     * the same content with the disposal-from-employee flag: written ("doColaborador":true, after "agora") only when
     * true, so every movement without it keeps the original bytes
     */
    public static String termHashContent(
            int id, String type, int personId, List<int[]> items, String text, Instant now, boolean fromEmployee) {
        StringBuilder sb = new StringBuilder("{\"id\":").append(id).append(",\"tipo\":");
        string(sb, type).append(",\"pessoa\":").append(personId).append(",\"itens\":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('[')
                    .append(items.get(i)[0])
                    .append(',')
                    .append(items.get(i)[1])
                    .append(']');
        }
        sb.append("],\"texto\":");
        string(sb, text).append(",\"agora\":");
        string(sb, isoMillis(now));
        if (fromEmployee) sb.append(",\"doColaborador\":true");
        return sb.append('}').toString();
    }

    /**
     * The text the inventory hash covers: {"id":..,"almox":..,"itens":[{"id":..,"q":..}...],"u":..,"agora":..}.
     * items = {materialId, counted} pairs.
     */
    public static String inventoryHashContent(int id, String warehouse, List<int[]> items, String user, Instant now) {
        StringBuilder sb = new StringBuilder("{\"id\":").append(id).append(",\"almox\":");
        string(sb, warehouse).append(",\"itens\":[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"id\":")
                    .append(items.get(i)[0])
                    .append(",\"q\":")
                    .append(items.get(i)[1])
                    .append('}');
        }
        sb.append("],\"u\":");
        string(sb, user).append(",\"agora\":");
        return string(sb, isoMillis(now)).append('}').toString();
    }

    /** the time inside the hash: UTC with exactly 3 decimals (cut, not rounded, to whole milliseconds); null stays null */
    public static String isoMillis(Instant t) {
        return t == null ? null : UTC_MILLIS.format(t.truncatedTo(ChronoUnit.MILLIS));
    }

    /**
     * a JSON string of v1: null -> null; " and \ escaped; \b \t \n \f \r short; other controls and lone surrogates as
     * lower-case \\uXXXX; everything else (U+2028, DEL, non-ASCII) as is
     */
    private static StringBuilder string(StringBuilder sb, String s) {
        if (s == null) return sb.append("null");
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\t' -> sb.append("\\t");
                case '\n' -> sb.append("\\n");
                case '\f' -> sb.append("\\f");
                case '\r' -> sb.append("\\r");
                default -> {
                    boolean lone = Character.isHighSurrogate(c)
                                    && (i + 1 >= s.length() || !Character.isLowSurrogate(s.charAt(i + 1)))
                            || Character.isLowSurrogate(c) && (i == 0 || !Character.isHighSurrogate(s.charAt(i - 1)));
                    if (c < 0x20 || lone) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"');
    }
}

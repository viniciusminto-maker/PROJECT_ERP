package com.projecterp.ponto.model;

import java.util.regex.Pattern;

/*
 * Classification of an event (hs_tb_01100) by its description, in ONE place: the rules that used to read the
 * description with a regex (smart punch suggestion and collective timesheet) now read the stored kind
 * (table event_kinds, migration V49, beside hs_tb_01100, which is never altered), and this classification is used
 * only
 *   - by the V49 fill (the same pattern strings, same precedence: EventKindsTest compares them);
 *   - when an event is created without a kind (the API classifies the description, so "Atraso" works as always);
 *   - as the fallback when an event has no event_kinds row (created by a path that does not classify, e.g. the
 *     desktop Saturno or the Saturno import): the rule then behaves exactly as before.
 * A renamed event keeps its stored kind (the update never reclassifies): that is the point.
 *
 * The values are the stored ones (and the contract values of enums.SuggestionKind / enums.InconsistencyKind).
 */
public final class EventKinds {
    private EventKinds() {}

    /** stored value of "not a deviation" / "no inconsistency" (NULL means not classified yet) */
    public static final String NONE = "none";

    // suggestion_kind
    public static final String ABSENCE = "absence";
    public static final String SURPLUS = "surplus";
    public static final String BANK = "bank";
    // inconsistency_kind (ABSENCE too)
    public static final String LATE = "late";
    public static final String EARLY_LEAVE = "early_leave";

    /* The pattern strings, written as in V49__event_kinds.sql (PostgreSQL ~*); the lowercase accented letters are in
     * the classes so the database matches them whatever its locale (Java has UNICODE_CASE anyway). */
    static final String RE_DEVIATION = "ATRASO|SA[IÍí]DA ANTECIP|FALTA|EXTRA|CR[EÉé]DITO|D[EÉé]BITO|BANCO";
    static final String RE_ABSENCE = "ATRASO|FALTA|D[EÉé]BITO|SA[IÍí]DA ANTECIP";
    static final String RE_SURPLUS = "EXTRA|CR[EÉé]DITO";
    static final String RE_INC_ABSENCE = "FALTA";
    static final String RE_INC_LATE = "ATRASO";
    static final String RE_INC_EARLY_LEAVE = "SA[IÍí]DA ANTECIPADA|SAIDAS ANTECIPADAS";

    private static final int I = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern DEVIATION = Pattern.compile(RE_DEVIATION, I);
    private static final Pattern P_ABSENCE = Pattern.compile(RE_ABSENCE, I);
    private static final Pattern P_SURPLUS = Pattern.compile(RE_SURPLUS, I);
    private static final Pattern INC_ABSENCE = Pattern.compile(RE_INC_ABSENCE, I);
    private static final Pattern INC_LATE = Pattern.compile(RE_INC_LATE, I);
    private static final Pattern INC_EARLY_LEAVE = Pattern.compile(RE_INC_EARLY_LEAVE, I);

    /** the suggestion kind of a description: absence, else surplus, else bank, else none */
    public static String suggestion(String description) {
        String d = description == null ? "" : description;
        if (P_ABSENCE.matcher(d).find()) return ABSENCE;
        if (P_SURPLUS.matcher(d).find()) return SURPLUS;
        if (DEVIATION.matcher(d).find()) return BANK;
        return NONE;
    }

    /** the inconsistency kind of a description: absence, else late, else early_leave, else none */
    public static String inconsistency(String description) {
        String d = description == null ? "" : description;
        if (INC_ABSENCE.matcher(d).find()) return ABSENCE;
        if (INC_LATE.matcher(d).find()) return LATE;
        if (INC_EARLY_LEAVE.matcher(d).find()) return EARLY_LEAVE;
        return NONE;
    }

    /** the stored suggestion kind, or the description's when it is not stored (NULL/blank) */
    public static String suggestion(String stored, String description) {
        return stored == null || stored.isBlank() ? suggestion(description) : stored;
    }

    /** the stored inconsistency kind, or the description's when it is not stored (NULL/blank) */
    public static String inconsistency(String stored, String description) {
        return stored == null || stored.isBlank() ? inconsistency(description) : stored;
    }
}

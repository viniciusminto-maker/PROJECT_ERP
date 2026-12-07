package com.projecterp.ponto.enums;

import com.projecterp.ponto.model.EventKinds;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/*
 * Category of an event in the smart punch suggestion (event_kinds.suggestion_kind, migration V49): absence
 * (falta/atraso/débito: the day closed short), surplus (extra/crédito: the day closed long), bank (another deviation,
 * e.g. banco de horas) or none (not a deviation). The contract value is the stored one; the classification of a
 * description is model.EventKinds.
 */
public enum SuggestionKind {
    NONE(EventKinds.NONE),
    ABSENCE(EventKinds.ABSENCE),
    SURPLUS(EventKinds.SURPLUS),
    BANK(EventKinds.BANK);

    private final String value;

    SuggestionKind(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    /** a deviation of the day (absence, surplus or bank) */
    public boolean deviation() {
        return this != NONE;
    }

    /** the contract/stored value; null when empty (not sent / not classified), an error when unknown */
    @JsonCreator
    public static SuggestionKind of(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(k -> k.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("invalid suggestion kind"));
    }

    /** the stored kind, or the description's when not stored (see EventKinds); an unknown stored value is none */
    public static SuggestionKind resolve(String stored, String description) {
        String v = EventKinds.suggestion(stored, description);
        return Arrays.stream(values())
                .filter(k -> k.value.equals(v))
                .findFirst()
                .orElse(NONE);
    }
}

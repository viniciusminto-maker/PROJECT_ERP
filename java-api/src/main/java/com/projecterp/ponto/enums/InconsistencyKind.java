package com.projecterp.ponto.enums;

import com.projecterp.ponto.model.EventKinds;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;

/*
 * Category of an event in the collective timesheet (event_kinds.inconsistency_kind, migration V49): absence (falta),
 * late (atraso), early_leave (saída antecipada) or none. The contract value is the stored one; the classification of
 * a description is model.EventKinds.
 */
public enum InconsistencyKind {
    NONE(EventKinds.NONE),
    ABSENCE(EventKinds.ABSENCE),
    LATE(EventKinds.LATE),
    EARLY_LEAVE(EventKinds.EARLY_LEAVE);

    private final String value;

    InconsistencyKind(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    /** the contract/stored value; null when empty (not sent / not classified), an error when unknown */
    @JsonCreator
    public static InconsistencyKind of(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(k -> k.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("invalid inconsistency kind"));
    }

    /** the stored kind, or the description's when not stored (see EventKinds); an unknown stored value is none */
    public static InconsistencyKind resolve(String stored, String description) {
        String v = EventKinds.inconsistency(stored, description);
        return Arrays.stream(values())
                .filter(k -> k.value.equals(v))
                .findFirst()
                .orElse(NONE);
    }
}

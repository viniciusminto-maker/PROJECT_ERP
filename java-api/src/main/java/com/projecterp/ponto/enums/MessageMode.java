package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * How often an app message is shown: ONCE (until the employee reads it) or ALWAYS (every punch in its period). The
 * contract value is in English; the stored value (msg_pessoas_api.ds_modo) stays the old one until the database rename
 * is turned on (docs/contrato/banco.md).
 */
public enum MessageMode {
    ONCE("once", "uma_vez"),
    ALWAYS("always", "sempre");

    private final String value;
    private final String stored;

    MessageMode(String value, String stored) {
        this.value = value;
        this.stored = stored;
    }

    @JsonValue
    public String value() {
        return value;
    }

    public String stored() {
        return stored;
    }

    /** the contract value; anything else is ALWAYS (as before: only "once" changes the default) */
    @JsonCreator
    public static MessageMode fromValue(String v) {
        return ONCE.value.equals(v) ? ONCE : ALWAYS;
    }

    /** the stored value; anything else is ALWAYS */
    public static MessageMode fromStored(String v) {
        return ONCE.stored.equals(v) ? ONCE : ALWAYS;
    }
}

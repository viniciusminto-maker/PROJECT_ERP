package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/** What a closure job does: close (old fechar) the chosen employees or the auto closure of the companies. */
public enum ClosureJobType {
    CLOSE("close"),
    AUTO("auto");

    private final String value;

    ClosureJobType(String value) {
        this.value = value;
    }

    /** the value in the JSON */
    @JsonValue
    public String value() {
        return value;
    }
}

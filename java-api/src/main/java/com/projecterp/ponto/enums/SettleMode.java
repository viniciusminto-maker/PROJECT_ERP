package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/*
 * Hour bank settlement when closing a period (body "settle", old "quitar"): positive (old "positivo"), negative
 * ("negativo"), both ("ambos"). code = p_quitar of calculo_006; label = the word written in the closure log and in the
 * message (PT-BR, as before).
 */
public enum SettleMode {
    POSITIVE("P", "positivo"),
    NEGATIVE("N", "negativo"),
    BOTH("A", "ambos");

    private final String code;
    private final String label;

    SettleMode(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static SettleMode of(String value) {
        if (value == null || value.isBlank()) return null;
        return Arrays.stream(values())
                .filter(m -> m.value().equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("invalid settle mode"));
    }
}

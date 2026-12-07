package com.projecterp.ponto.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * The two justification lists (Registrations -> Justifications): PUNCH = reasons of a punch included or fixed
 * (hs_tb_01210, what fk_just_01310 of a punch points to); ALLOWANCE = allowance justifications (hs_tb_01180). The path
 * value is the one in the route (/api/justifications/{type}).
 */
public enum JustificationType {
    PUNCH("punch"),
    ALLOWANCE("allowance");

    private final String path;

    JustificationType(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static Optional<JustificationType> fromPath(String value) {
        return Arrays.stream(values()).filter(t -> t.path.equals(value)).findFirst();
    }
}

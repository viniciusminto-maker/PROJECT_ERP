package com.projecterp.ponto.enums;

import java.util.Arrays;
import java.util.Optional;

/*
 * The two tolerance tables of the Saturno: late arrivals (hs_tb_01090) and overtime (hs_tb_01080). The path value is
 * English (the legacy route used "atrasos" and "hextra").
 */
public enum ToleranceType {
    LATE("late"),
    OVERTIME("overtime");

    private final String path;

    ToleranceType(String path) {
        this.path = path;
    }

    public String path() {
        return path;
    }

    public static Optional<ToleranceType> fromPath(String value) {
        return Arrays.stream(values()).filter(t -> t.path.equals(value)).findFirst();
    }
}

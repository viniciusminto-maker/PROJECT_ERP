package com.projecterp.ponto.enums;

import java.util.Arrays;
import java.util.Optional;

/*
 * The registrations a person points to (hs_tb_01170): company, schedule, roster and calculation parameter. key = the
 * value in the route (/api/registrations/usedBy/{type}/{id}); label = the caption in the CSV header ("Código empresa").
 */
public enum RegistrationType {
    COMPANY("company", "Empresa"),
    SCHEDULE("schedule", "Horário"),
    ROSTER("roster", "Escala"),
    PARAMETER("parameter", "Parâmetro");

    private final String key;
    private final String label;

    RegistrationType(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public static Optional<RegistrationType> fromKey(String key) {
        return Arrays.stream(values()).filter(t -> t.key.equals(key)).findFirst();
    }
}

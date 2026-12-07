package com.projecterp.ponto.enums;

import java.util.Arrays;

/**
 * Nature (indicator category) of an event, hs_tb_01340.st_tipo_tb_01340: the stored code, the name the screen shows and
 * the sign (+ adds hours, - subtracts).
 */
public enum EventNature {
    DN("Horas normais", "+"),
    NN("Horas noturnas / adicional noturno", "+"),
    DE("Horas extras", "+"),
    DC("Créditos (banco de horas / compensação)", "+"),
    FA("Faltas e atrasos", "-"),
    DP("Débitos (banco de horas / compensação)", "-");

    private final String label;
    private final String sign;

    EventNature(String label, String sign) {
        this.label = label;
        this.sign = sign;
    }

    public String label() {
        return label;
    }

    public String sign() {
        return sign;
    }

    /** the nature of a stored code; null when it is empty or unknown */
    public static EventNature fromCode(String code) {
        if (code == null) return null;
        return Arrays.stream(values())
                .filter(n -> n.name().equals(code))
                .findFirst()
                .orElse(null);
    }
}

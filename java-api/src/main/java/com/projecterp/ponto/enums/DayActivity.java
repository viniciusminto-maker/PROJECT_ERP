package com.projecterp.ponto.enums;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/*
 * Activity of a day (hs_tb_01310.cd_atv_01310 of the day control row). The stored codes do not change (Saturno table);
 * the label is the text the screens show (PT-BR).
 */
public enum DayActivity {
    NORMAL(1, "Dia normal"),
    VACATION(2, "Férias"),
    LEAVE(3, "Afastamento"),
    DISMISSED(4, "Desligado"),
    DAY_OFF(5, "Folga"),
    COMPENSATED(6, "Compensado"),
    BRIDGE(7, "Ponte"),
    REST(8, "Descanso"),
    HOLIDAY(9, "Feriado"),
    COMPENSATION_CREDIT(10, "Crédito de compensação"),
    MATERNITY(11, "Maternidade");

    private final int code;
    private final String label;

    DayActivity(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    /** the activity of a stored code; null when the code is unknown */
    public static DayActivity of(Integer code) {
        if (code == null) return null;
        return Arrays.stream(values()).filter(a -> a.code == code).findFirst().orElse(null);
    }

    /** the label of a stored code; null when unknown */
    public static String labelOf(Integer code) {
        DayActivity a = of(code);
        return a == null ? null : a.label;
    }

    /** code (as text) -> label, in code order: the "activities" object of the screens */
    public static Map<String, String> labels() {
        Map<String, String> m = new LinkedHashMap<>();
        for (DayActivity a : values()) m.put(String.valueOf(a.code), a.label);
        return m;
    }
}

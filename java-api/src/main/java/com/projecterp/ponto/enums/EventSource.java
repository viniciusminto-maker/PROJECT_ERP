package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/*
 * Where an event of a day comes from in the timesheet grid (computed, never stored). Sent in lower case:
 *   calculation (old "calculo": hs_tb_01320), allowance ("abono": hs_tb_01321), posting ("lancamento": hs_tb_01322).
 */
public enum EventSource {
    CALCULATION,
    ALLOWANCE,
    POSTING;

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}

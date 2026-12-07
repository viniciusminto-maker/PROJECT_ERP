package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Locale;

/*
 * Status of a day in the timesheet grid (computed, never stored). Sent in lower case:
 *   not_calculated (old nao_calculado), day_off (folga), holiday (feriado), vacation (ferias), leave (afastamento),
 *   dismissed (desligado), absence (falta), alert (alerta), ok (ok).
 */
public enum DayStatus {
    NOT_CALCULATED,
    DAY_OFF,
    HOLIDAY,
    VACATION,
    LEAVE,
    DISMISSED,
    ABSENCE,
    ALERT,
    OK;

    @JsonValue
    public String value() {
        return name().toLowerCase(Locale.ROOT);
    }
}

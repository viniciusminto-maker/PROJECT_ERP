package com.projecterp.ponto.enums;

import java.util.Locale;

/*
 * What a batch change of the timesheet writes on the days (POST /api/timesheet/days/{field}). Path value in lower case:
 * activity (old atividade), schedule (horario), parameter (parametro).
 */
public enum TimesheetDayField {
    ACTIVITY("Atividade"),
    SCHEDULE("Horário"),
    PARAMETER("Parâmetro");

    private final String label;

    TimesheetDayField(String label) {
        this.label = label;
    }

    /** the name the messages show (PT-BR) */
    public String label() {
        return label;
    }

    /** the field of a path value (activity|schedule|parameter) */
    public static TimesheetDayField fromPath(String value) {
        return valueOf(value.toUpperCase(Locale.ROOT));
    }
}

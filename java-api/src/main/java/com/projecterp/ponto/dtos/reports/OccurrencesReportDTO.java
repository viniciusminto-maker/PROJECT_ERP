package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.util.List;

/** Occurrences report: old { ok, periodo, ocorrencias }. */
public record OccurrencesReportDTO(PeriodDTO period, List<Occurrence> occurrences) {

    /*
     * Old ocorrencias[]: data (date as the function writes it, dd/mm/yyyy), semana (weekday), empresa, departamento, cargo,
     * pk, cracha, nome, tipo, horas (HH:MM with sign, or null).
     */
    public record Occurrence(
            String date,
            String weekday,
            String company,
            String department,
            String jobTitle,
            Integer employeeId,
            String badge,
            String name,
            String type,
            String hours) {}
}

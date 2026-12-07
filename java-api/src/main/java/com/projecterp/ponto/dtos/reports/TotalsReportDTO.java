package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Totals report: old { ok, periodo, linhas, eventos }. */
public record TotalsReportDTO(PeriodDTO period, List<Row> rows, List<Event> events) {

    /** old linhas[]: pk, empresa, departamento, cracha, nome, valores (event id -> total) */
    public record Row(
            Integer employeeId,
            String company,
            String department,
            String badge,
            String name,
            Map<String, BigDecimal> values) {}

    /** old eventos[]: id, codigo, descricao, monetario */
    public record Event(Integer id, Integer code, String description, boolean monetary) {}
}

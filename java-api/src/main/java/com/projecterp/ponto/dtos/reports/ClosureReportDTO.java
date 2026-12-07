package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.math.BigDecimal;
import java.util.List;

/*
 * Closure report, one employee (old pessoas[]: empresa, cnpj, periodo, departamento, cracha, folha, nome, cargo, situacao,
 * eventos). The answer is the array (old { ok, pessoas }).
 */
public record ClosureReportDTO(
        String company,
        String cnpj,
        PeriodDTO period,
        String department,
        String badge,
        String payrollCode,
        String name,
        String jobTitle,
        String status,
        List<Event> events) {

    /*
     * Old eventos[]: codigo, descricao, valor, tipoValor (H hours, D days, V value), exibicao (display: HH:MM for hours,
     * "0,00" otherwise), folha (payroll flag), resumo.
     */
    public record Event(
            Integer code,
            String description,
            BigDecimal value,
            String valueType,
            String display,
            Boolean payroll,
            Boolean summary) {}
}

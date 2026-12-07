package com.projecterp.ponto.dtos.events;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** creates (no id) or saves (id) a summary/payroll event */
public record SummarySaveDTO(
        @Positive(message = "Evento de resumo inválido.") Integer id,
        Integer code,
        @Size(max = 200, message = "Descrição grande demais.") String description,
        Boolean generatesSummary,
        Boolean payroll) {}

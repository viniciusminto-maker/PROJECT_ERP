package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * the wizard save: mode bank | overtime | compensation; percentages only for overtime (50 to 300); weekly rest choices
 * as in SimpleParameterDTO. code/description: for a new parameter (empty code = next free one).
 */
public record SimpleParameterSaveDTO(
        Integer code,
        @Size(max = 500, message = "Nome do parâmetro grande demais.") String description,
        String mode,
        @Valid SimplePercentagesInputDTO percentages,
        String weeklyRestBank,
        String weeklyRestCompensation) {}

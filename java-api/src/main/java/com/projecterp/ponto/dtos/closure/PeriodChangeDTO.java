package com.projecterp.ponto.dtos.closure;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

/*
 * Body of "change the open period" and "reopen a closed period" (old { empresa, ini, fim, confirmarPulo }).
 *
 * @param confirmSkip the user confirmed that days of the open period stay without calculation (old confirmarPulo)
 */
public record PeriodChangeDTO(
        @NotNull(message = "Informe a empresa.") @Positive(message = "Empresa inválida.") Integer companyId,
        LocalDate start,
        LocalDate end,
        Boolean confirmSkip) {}

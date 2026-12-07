package com.projecterp.ponto.dtos.closure;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Body with only the company (old { empresa }): open previous period, back to the open period. */
public record CompanyIdDTO(
        @NotNull(message = "Informe a empresa.") @Positive(message = "Empresa inválida.") Integer companyId) {}

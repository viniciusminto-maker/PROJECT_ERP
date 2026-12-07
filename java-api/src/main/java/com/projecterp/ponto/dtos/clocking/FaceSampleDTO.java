package com.projecterp.ponto.dtos.clocking;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** POST /api/sync/faces/sample (old pk, descriptor): a face sample of a punch with 75%+ to learn. */
public record FaceSampleDTO(
        @NotNull(message = "Amostra inválida.") @Positive(message = "Amostra inválida.") Integer employeeId,
        @Size(max = 128, message = "Amostra inválida.") List<Double> descriptor) {}

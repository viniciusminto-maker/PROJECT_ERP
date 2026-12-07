package com.projecterp.ponto.dtos.clocking;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/**
 * POST /api/clocking/register (old pk, source, rosto): punch by face recognition on the web. face = the NR-1 reading of
 * the face at the punch (only numbers; saved only when the employee's company turned NR-1 on).
 */
public record RegisterPunchDTO(
        @NotNull(message = "Colaborador obrigatório.") @Positive(message = "Colaborador obrigatório.")
                Integer employeeId,
        @Size(max = 60, message = "Origem inválida.") String source,
        JsonNode face) {}

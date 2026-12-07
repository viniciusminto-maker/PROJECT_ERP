package com.projecterp.ponto.dtos.solicitations;

import jakarta.validation.constraints.Size;

/** HR rejecting a request. Old field: resposta -> answer (the employee sees it in the app; 3 to 500 characters). */
public record SolicitationRejectDTO(@Size(max = 5000, message = "Resposta grande demais.") String answer) {}

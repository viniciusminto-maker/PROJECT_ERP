package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.constraints.Size;

/** cancel of a pending movement; the reason is cut to 300 characters */
public record MovementCancelDTO(@Size(max = 2000, message = "Motivo grande demais.") String reason) {}

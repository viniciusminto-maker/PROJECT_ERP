package com.projecterp.ponto.dtos.tenants;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** cancellation: date (today or before = now), reason (10+ characters) and the term read ("only takes it off the air") */
public record CancelRequestDTO(
        LocalDate date, @Size(max = 5000, message = "Motivo grande demais.") String reason, Boolean acknowledged) {}

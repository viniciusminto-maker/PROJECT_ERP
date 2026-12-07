package com.projecterp.ponto.dtos.tenants;

import com.projecterp.ponto.enums.CancellationStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** a cancellation still in force */
public record CancellationDTO(
        String id,
        String label,
        LocalDate date,
        String reason,
        String by,
        LocalDateTime registeredAt,
        CancellationStatus status,
        String result,
        LocalDateTime processedAt) {}

package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** a published document in the list, with its signature counts (seen = opened but not signed) */
public record DocumentSummaryDTO(
        int id,
        String title,
        String description,
        String type,
        String source,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDateTime createdAt,
        String createdBy,
        int total,
        int signed,
        int seen) {}

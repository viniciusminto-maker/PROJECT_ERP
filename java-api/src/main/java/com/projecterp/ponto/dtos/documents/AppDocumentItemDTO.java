package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** a document of the employee in the app (pending first) */
public record AppDocumentItemDTO(
        int signatureId,
        String title,
        String description,
        String type,
        String source,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDateTime publishedAt,
        String status,
        LocalDateTime signedAt) {}

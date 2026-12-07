package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** a copy found by the search */
public record SignatureSearchItemDTO(
        int signatureId,
        int documentId,
        String title,
        String type,
        String source,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDateTime publishedAt,
        int personId,
        String name,
        Long badge,
        String company,
        String department,
        String jobTitle,
        String status,
        LocalDateTime seenAt,
        LocalDateTime signedAt,
        Float similarity) {}

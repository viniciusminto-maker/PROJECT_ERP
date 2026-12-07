package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** a published document (detail screen); page/x/y/w/h only for PDF, htmlPosition (marker|end) only for HTML */
public record DocumentDTO(
        int id,
        String title,
        String description,
        String type,
        String source,
        String fileName,
        Integer page,
        Float x,
        Float y,
        Float w,
        Float h,
        String htmlPosition,
        LocalDate periodStart,
        LocalDate periodEnd,
        LocalDateTime createdAt,
        String createdBy) {}

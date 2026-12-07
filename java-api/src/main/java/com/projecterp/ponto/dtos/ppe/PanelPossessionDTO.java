package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** a material an employee holds (panel and reports); nextReplacement "yyyy-mm-dd" */
public record PanelPossessionDTO(
        int personId,
        String name,
        Long badge,
        String jobTitle,
        int materialId,
        String description,
        String caNumber,
        int balance,
        OffsetDateTime lastDelivery,
        String nextReplacement) {}

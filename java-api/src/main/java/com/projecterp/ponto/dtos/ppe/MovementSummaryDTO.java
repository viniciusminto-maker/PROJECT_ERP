package com.projecterp.ponto.dtos.ppe;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** a movement in the list; items "2x LUVA, 1x BOTA", quantity = sum of the items */
public record MovementSummaryDTO(
        int id,
        String code,
        String type,
        String status,
        int personId,
        String name,
        Long badge,
        String warehouse,
        String destinationWarehouse,
        OffsetDateTime createdAt,
        String createdBy,
        OffsetDateTime completedAt,
        String completedBy,
        BigDecimal faceSimilarity,
        Boolean faceChecked,
        String items,
        int quantity) {}

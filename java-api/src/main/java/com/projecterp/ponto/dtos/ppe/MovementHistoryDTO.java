package com.projecterp.ponto.dtos.ppe;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * a movement of an employee (history, app requests)
 *
 * @param type DELIVERY, RETURN, TRANSFER or DISPOSAL
 * @param status PENDING, IN_TRANSIT, COMPLETED or CANCELLED
 * @param items "2x LUVA, 1x BOTA"
 */
public record MovementHistoryDTO(
        int id,
        String code,
        String type,
        String status,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt,
        BigDecimal faceSimilarity,
        String items) {}

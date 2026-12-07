package com.projecterp.ponto.dtos.ppe;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * a movement with the employee, company, warehouses, reason and how it was completed (no binary data); fromEmployee =
 * a disposal of an item that was with the employee (the stock did not change)
 */
public record MovementDTO(
        int id,
        String code,
        String type,
        String status,
        int personId,
        String name,
        Long badge,
        Integer companyId,
        String company,
        String companyDocument,
        String jobTitle,
        String warehouse,
        String warehouseName,
        String destinationWarehouse,
        String destinationName,
        Integer reasonId,
        String reason,
        String notes,
        String createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt,
        String completedBy,
        BigDecimal faceSimilarity,
        Boolean faceChecked,
        String confirmation,
        String hash,
        String ip,
        String geolocation,
        String termText,
        OffsetDateTime arrivedAt,
        String receivedBy,
        OffsetDateTime cancelledAt,
        String cancelledBy,
        String cancelReason,
        String offlineId,
        OffsetDateTime sentAt,
        boolean hasPhoto,
        boolean hasItemPhoto,
        boolean hasSignature,
        boolean fromEmployee) {}

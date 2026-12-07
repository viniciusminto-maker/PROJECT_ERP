package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** an inventory already made: items counted, how many differed and the sum of the differences */
public record InventoryHistoryDTO(
        int id,
        String code,
        OffsetDateTime createdAt,
        String createdBy,
        String notes,
        int itemCount,
        int divergentCount,
        int difference) {}

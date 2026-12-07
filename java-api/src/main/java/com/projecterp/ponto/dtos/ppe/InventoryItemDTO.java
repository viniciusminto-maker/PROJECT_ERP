package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;

/** an active material that controls stock and its quantity in the warehouse */
public record InventoryItemDTO(
        int id,
        String code,
        String description,
        String caNumber,
        PpeMaterialType type,
        boolean hasPhoto,
        int quantity) {}

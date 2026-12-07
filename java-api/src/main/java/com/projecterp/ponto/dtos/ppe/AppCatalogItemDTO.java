package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;

/** an active material in the app catalog (no stock or price) */
public record AppCatalogItemDTO(
        int id,
        String code,
        String description,
        PpeMaterialType type,
        String caNumber,
        String caValidUntil,
        boolean caExpired,
        Long caDaysLeft,
        boolean hasPhoto,
        Integer replacementDays,
        String caStatus,
        String caManufacturer,
        String caEquipment,
        String photoSource) {}

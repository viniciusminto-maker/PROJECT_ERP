package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;
import java.util.Map;

/** an active material in the offline package of the app */
public record OfflineMaterialDTO(
        int id,
        String code,
        String description,
        PpeMaterialType type,
        String caNumber,
        String caValidUntil,
        boolean caExpired,
        boolean hasPhoto,
        Integer replacementDays,
        boolean controlsStock,
        int stock,
        Map<String, Integer> stockByWarehouse,
        int inCirculation,
        String caStatus,
        String caManufacturer,
        String caEquipment,
        String photoSource) {}

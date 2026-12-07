package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;
import java.math.BigDecimal;
import java.util.Map;

/**
 * a material with its stock and the CA validity (the official registry wins over what was saved in the material)
 *
 * @param caValidUntil "yyyy-mm-dd"
 * @param stockByWarehouse quantity in each warehouse code
 * @param inCirculation delivered minus returned (completed movements)
 * @param caDaysLeft days until the CA validity (negative = expired); null without validity
 */
public record MaterialDTO(
        int id,
        String code,
        String description,
        PpeMaterialType type,
        String caNumber,
        String caValidUntil,
        String caStatus,
        String caManufacturer,
        String caEquipment,
        Integer replacementDays,
        BigDecimal unitPrice,
        int minimumStock,
        Integer maxRequest,
        boolean controlsStock,
        boolean active,
        boolean hasPhoto,
        String photoSource,
        int stock,
        Map<String, Integer> stockByWarehouse,
        int inCirculation,
        boolean caOfficial,
        boolean caExpired,
        Long caDaysLeft) {}

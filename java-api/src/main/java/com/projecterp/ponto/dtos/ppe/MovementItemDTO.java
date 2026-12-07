package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;
import java.math.BigDecimal;

/**
 * a line of a movement; caNumber is the one saved at completion (or the material's), the validity comes from the
 * official registry when the CA is there
 */
public record MovementItemDTO(
        int materialId,
        String materialCode,
        String description,
        PpeMaterialType materialType,
        boolean hasPhoto,
        int quantity,
        String caNumber,
        String caValidUntil,
        String caStatus,
        boolean caOfficial,
        boolean caExpired,
        Long caDaysLeft,
        BigDecimal unitPrice,
        Integer reasonId,
        String reason,
        Boolean returnsToStock,
        String nextReplacement,
        Integer replacementDays) {}

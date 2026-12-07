package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;
import java.time.OffsetDateTime;

/**
 * a material the employee holds (delivered minus returned, only above zero)
 *
 * @param nextReplacement "yyyy-mm-dd" of the last delivery, or null
 */
public record PossessionDTO(
        int materialId,
        String description,
        String caNumber,
        PpeMaterialType type,
        boolean hasPhoto,
        int balance,
        OffsetDateTime lastDelivery,
        String nextReplacement) {}

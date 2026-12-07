package com.projecterp.ponto.dtos.tenants;

import com.projecterp.ponto.enums.ActivationReason;
import java.time.LocalDateTime;

/** a recorded activation (it never changes) */
public record ActivationDTO(
        Long id,
        String tenant,
        String label,
        LocalDateTime at,
        String by,
        ActivationReason reason,
        String document,
        String attachmentName) {}

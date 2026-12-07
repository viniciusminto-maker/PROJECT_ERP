package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** a pending delivery (request) in the offline package */
public record OfflinePendingDTO(
        int id,
        String code,
        int personId,
        String name,
        OffsetDateTime createdAt,
        String createdBy,
        String warehouse,
        String items) {}

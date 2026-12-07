package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** what an employee holds, in the offline package */
public record OfflinePossessionDTO(
        int personId, int materialId, int balance, OffsetDateTime lastDelivery, String nextReplacement) {}

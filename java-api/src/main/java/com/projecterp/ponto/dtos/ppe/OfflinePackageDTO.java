package com.projecterp.ponto.dtos.ppe;

import java.time.Instant;
import java.util.List;

/** what the app needs to work WITHOUT internet */
public record OfflinePackageDTO(
        Instant generatedAt,
        List<OfflineMaterialDTO> materials,
        List<OfflinePersonDTO> people,
        List<OfflineProfileDTO> profiles,
        List<OfflinePossessionDTO> possession,
        List<OfflinePendingDTO> pending,
        List<OfflineStockDTO> stock,
        OfflineSupportDTO support) {}

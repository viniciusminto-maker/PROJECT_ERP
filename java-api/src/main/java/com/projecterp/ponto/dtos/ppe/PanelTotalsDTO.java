package com.projecterp.ponto.dtos.ppe;

/** the panel counters */
public record PanelTotalsDTO(
        int materials,
        int withCa,
        int caExpired,
        int caExpiring,
        long stock,
        long inCirculation,
        int lowStock,
        int replacementOverdue,
        int replacementSoon,
        int possessionCaExpired,
        long pending,
        long inTransit) {}

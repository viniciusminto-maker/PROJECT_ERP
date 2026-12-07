package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** the PPE panel: CA validity, replacements, who holds what, stock and pending movements */
public record PanelDTO(
        PanelSettingsDTO settings,
        PanelTotalsDTO totals,
        List<MaterialDTO> caExpired,
        List<MaterialDTO> caExpiring,
        List<MaterialDTO> lowStock,
        List<PanelPossessionDTO> possession,
        List<PanelPossessionDTO> possessionCaExpired,
        List<MonthlyDTO> monthly,
        CaRegistryStatusDTO caRegistry) {}

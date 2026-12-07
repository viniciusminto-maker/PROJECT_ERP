package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** warehouses, reasons, settings (null without the row) and the official CA registry status (null when unreachable) */
public record SupportDTO(
        List<WarehouseDTO> warehouses,
        List<ReasonDTO> reasons,
        PpeSettingsDTO settings,
        CaRegistryStatusDTO caRegistry) {}

package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** the PPE screen of the employee in the app; manager = is a materials manager */
public record AppHomeDTO(
        AppEmployeeDTO employee,
        boolean manager,
        List<PossessionDTO> possession,
        List<ProfileItemDTO> profile,
        List<AppCatalogItemDTO> catalog,
        List<MovementHistoryDTO> requests) {}

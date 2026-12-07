package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** the PPE file of an employee: profile, what they hold, the materials of both and the last 40 movements */
public record EmployeeFileDTO(
        EmployeeDTO employee,
        List<ProfileItemDTO> profile,
        List<PossessionDTO> possession,
        List<MaterialDTO> materials,
        List<MovementHistoryDTO> history) {}

package com.projecterp.ponto.dtos.maintenance;

import java.util.List;

/** what the general maintenance can change and the situation types it launches */
public record MaintenanceOptionsDTO(List<MaintenanceOptionDTO> options, List<String> situations) {}

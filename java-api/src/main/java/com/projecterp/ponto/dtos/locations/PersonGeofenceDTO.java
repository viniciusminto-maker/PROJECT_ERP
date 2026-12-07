package com.projecterp.ponto.dtos.locations;

import java.util.List;

/** the fences of an employee (active first), the first of them and the last known position (or null) */
public record PersonGeofenceDTO(List<FenceDTO> fences, FenceDTO fence, LastLocationDTO lastLocation) {}

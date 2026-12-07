package com.projecterp.ponto.dtos.locations;

/** a virtual fence of an employee: center, radius in meters, name and whether it is active */
public record FenceDTO(Integer id, Double lat, Double lng, Long radius, String name, Boolean active) {}

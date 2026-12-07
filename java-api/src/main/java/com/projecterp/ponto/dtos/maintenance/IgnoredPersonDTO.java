package com.projecterp.ponto.dtos.maintenance;

/** a person left out of a maintenance and the reason */
public record IgnoredPersonDTO(Integer personId, String name, String reason) {}

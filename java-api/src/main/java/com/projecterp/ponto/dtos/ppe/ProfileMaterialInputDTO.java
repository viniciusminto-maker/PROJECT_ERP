package com.projecterp.ponto.dtos.ppe;

/** a material of a profile sent by the screen; quantity at least 1 (default 1), replacementDays 0/empty = none */
public record ProfileMaterialInputDTO(Integer materialId, Integer quantity, Integer replacementDays) {}

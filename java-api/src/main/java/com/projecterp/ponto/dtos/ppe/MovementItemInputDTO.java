package com.projecterp.ponto.dtos.ppe;

/** a line of a new movement; reasonId is optional (return/disposal get the default reason) */
public record MovementItemInputDTO(Integer materialId, Integer quantity, Integer reasonId) {}

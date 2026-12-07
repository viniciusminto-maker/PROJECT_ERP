package com.projecterp.ponto.dtos.ppe;

/** an item asked in the app (quantity 1..99) */
public record AppRequestItemDTO(Integer materialId, Integer quantity) {}

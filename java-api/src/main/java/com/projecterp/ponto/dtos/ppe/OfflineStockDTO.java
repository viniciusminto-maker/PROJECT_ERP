package com.projecterp.ponto.dtos.ppe;

/** the stock of a material in a warehouse */
public record OfflineStockDTO(String warehouse, int materialId, int quantity) {}

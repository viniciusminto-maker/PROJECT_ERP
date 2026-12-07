package com.projecterp.ponto.dtos.ppe;

/** the stock of a material in one warehouse */
public record MaterialStockDTO(String warehouse, String description, int quantity, String location) {}

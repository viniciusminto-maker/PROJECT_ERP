package com.projecterp.ponto.dtos.ppe;

/** a movement reason; type 0 delivery, 1 return, 2 loss, 3 disposal */
public record ReasonDTO(int id, String code, String description, int type, boolean returnsToStock, boolean active) {}

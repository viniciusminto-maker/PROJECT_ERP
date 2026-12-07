package com.projecterp.ponto.dtos.nr1;

/** an employee: id, name ("#id" when not found) and badge */
public record Nr1PersonRefDTO(int personId, String name, Long badge) {}

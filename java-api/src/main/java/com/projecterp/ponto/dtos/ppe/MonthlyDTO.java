package com.projecterp.ponto.dtos.ppe;

/** quantity delivered or returned in a month ("yyyy-mm"); type DELIVERY or RETURN */
public record MonthlyDTO(String month, String type, int quantity) {}

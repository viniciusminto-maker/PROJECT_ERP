package com.projecterp.ponto.dtos.ppe;

/** a CA of the official registry (CAEPI / MTE); validUntil "yyyy-mm-dd" */
public record CaDTO(
        String number,
        String validUntil,
        String status,
        String manufacturer,
        String equipment,
        String description,
        String brand,
        String reference,
        String color,
        String approvedFor,
        String standard,
        String nature) {}

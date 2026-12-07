package com.projecterp.ponto.dtos.ppe;

/** a material a job title asks for (largest quantity, shortest replacement) */
public record OfflineProfileDTO(int jobTitleId, int materialId, int quantity, Integer replacementDays) {}

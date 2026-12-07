package com.projecterp.ponto.dtos.ppe;

/** a material of a profile */
public record ProfileMaterialDTO(
        int profileId, int materialId, int quantity, Integer replacementDays, String description, String caNumber) {}

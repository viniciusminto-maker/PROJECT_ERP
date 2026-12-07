package com.projecterp.ponto.dtos.ppe;

/**
 * a material the employee's job title profiles ask for
 *
 * @param quantity the largest quantity among the profiles
 * @param replacementDays the shortest replacement period (profile, or the material's)
 * @param profiles profile descriptions separated by ", "
 */
public record ProfileItemDTO(int materialId, int quantity, Integer replacementDays, String profiles) {}

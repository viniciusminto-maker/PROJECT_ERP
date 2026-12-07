package com.projecterp.ponto.dtos.registrations;

/**
 * the parameter wizard: mode read from the day overtime table (bank | overtime | compensation | other), the percentages
 * and the weekly rest choice of each mode (weeklyRestBank: overtime100 | bank100 | bank; weeklyRestCompensation:
 * pay100 | compensation)
 */
public record SimpleParameterDTO(
        Integer id,
        Integer code,
        String description,
        long activeEmployeeCount,
        String mode,
        String currentDescription,
        SimplePercentagesDTO percentages,
        String weeklyRestBank,
        String weeklyRestCompensation) {}

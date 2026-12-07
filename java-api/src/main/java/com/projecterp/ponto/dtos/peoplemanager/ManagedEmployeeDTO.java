package com.projecterp.ponto.dtos.peoplemanager;

/** an active employee the grant reaches (no photo: review N6) */
public record ManagedEmployeeDTO(
        Integer id,
        String name,
        Long badge,
        String payrollCode,
        String jobTitle,
        boolean hasFace,
        boolean hasDescriptor) {}

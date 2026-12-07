package com.projecterp.ponto.dtos.ppe;

/** an employee with company and job title */
public record EmployeeDTO(
        int personId,
        String name,
        Long badge,
        String jobTitle,
        Integer jobTitleId,
        String company,
        Integer companyId,
        boolean hasFace) {}

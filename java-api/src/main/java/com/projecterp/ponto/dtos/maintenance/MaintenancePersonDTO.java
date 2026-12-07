package com.projecterp.ponto.dtos.maintenance;

/** a person of the maintenance selection */
public record MaintenancePersonDTO(
        Integer personId,
        String name,
        String payrollCode,
        Long badge,
        String company,
        String department,
        String jobTitle,
        String workday,
        String parameter,
        boolean dismissed) {}

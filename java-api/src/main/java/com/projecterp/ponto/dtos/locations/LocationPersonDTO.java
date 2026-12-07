package com.projecterp.ponto.dtos.locations;

/** the employee of the report */
public record LocationPersonDTO(
        Integer personId, String name, Long badge, String payrollCode, String company, String department) {}

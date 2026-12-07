package com.projecterp.ponto.dtos.ppe;

/** an active employee found by name or badge */
public record EmployeeSummaryDTO(
        int personId, String name, Long badge, String jobTitle, String company, boolean hasFace) {}

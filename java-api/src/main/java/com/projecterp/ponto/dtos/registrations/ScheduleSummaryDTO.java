package com.projecterp.ponto.dtos.registrations;

/** a schedule in the list: type, weekly hours (HH:MM), active employees and the first two working days */
public record ScheduleSummaryDTO(
        Integer id,
        Integer code,
        String description,
        String type,
        String weeklyHours,
        long activeEmployeeCount,
        String summary) {}

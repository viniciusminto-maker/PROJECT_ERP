package com.projecterp.ponto.dtos.calendars;

/** a holiday calendar in the list, with how many holidays it has and how many active employees use it */
public record CalendarSummaryDTO(
        Integer id, Integer code, String description, long holidayCount, long activeEmployeeCount) {}

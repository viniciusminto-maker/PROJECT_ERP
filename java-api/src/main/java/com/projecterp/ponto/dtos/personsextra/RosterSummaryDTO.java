package com.projecterp.ponto.dtos.personsextra;

/** a roster of the list; start "yyyy-mm-dd"; active employees on it */
public record RosterSummaryDTO(
        Integer id,
        Integer code,
        String description,
        String start,
        Integer workDays,
        Integer restDays,
        int activeEmployeeCount) {}

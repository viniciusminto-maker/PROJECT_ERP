package com.projecterp.ponto.dtos.personsextra;

/** a stored validity of the timeline: H (schedule) or E (roster), dates "yyyy-mm-dd" (end null = open) */
public record WorkdayValidityDTO(
        Integer id, String type, Integer referenceId, String description, String start, String end, Integer code) {}

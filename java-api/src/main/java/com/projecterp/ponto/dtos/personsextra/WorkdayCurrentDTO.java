package com.projecterp.ponto.dtos.personsextra;

/** the schedule (type H) or roster (type E) of the person now */
public record WorkdayCurrentDTO(String type, String description, Integer code) {}

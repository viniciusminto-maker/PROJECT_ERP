package com.projecterp.ponto.dtos.personsextra;

/** a day of the roster sequence: T (work, with its schedule), F (day off) or D (rest) */
public record RosterDayDTO(Integer order, Integer scheduleId, String type, Integer scheduleCode, String schedule) {}

package com.projecterp.ponto.dtos.personsextra;

import jakarta.validation.constraints.Size;

/** a day of the roster sequence: T (work, needs the schedule), F (day off) or D (rest) */
public record RosterDayInputDTO(@Size(max = 1, message = "Tipo de dia inválido.") String type, Integer scheduleId) {}

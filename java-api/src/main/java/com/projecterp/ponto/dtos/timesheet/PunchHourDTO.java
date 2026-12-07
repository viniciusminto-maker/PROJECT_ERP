package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;

/** A punch time to include. Old fields: hora -> time ("HH:MM"), deslocamento -> dayOffset (-1, 0 or 1; other = 0). */
public record PunchHourDTO(@Size(max = 10, message = "Hora inválida.") String time, Integer dayOffset) {}

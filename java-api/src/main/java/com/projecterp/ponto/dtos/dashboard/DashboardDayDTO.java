package com.projecterp.ponto.dtos.dashboard;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;

/** one day of the daily series, written as a compact array [date, employeeId, eventId, minutes] */
@JsonFormat(shape = JsonFormat.Shape.ARRAY)
@JsonPropertyOrder({"date", "employeeId", "eventId", "minutes"})
public record DashboardDayDTO(String date, Integer employeeId, Integer eventId, int minutes) {}

package com.projecterp.ponto.dtos.timesheet;

import java.time.LocalDate;

/** Recalculates a period. Old fields: pk -> employeeId, ini -> start, fim -> end. */
public record CalculateDTO(Integer employeeId, LocalDate start, LocalDate end) {}

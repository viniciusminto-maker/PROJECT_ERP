package com.projecterp.ponto.dtos.timesheet;

import java.time.LocalDate;

/** A period, both ends included ("yyyy-mm-dd"). Old fields: ini -> start, fim -> end. */
public record PeriodDTO(LocalDate start, LocalDate end) {}

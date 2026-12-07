package com.projecterp.ponto.dtos.timesheet;

/** An on-call period. Old fields: id, inicio -> start, fim -> end ("yyyy-mm-ddTHH:MM"). */
public record StandbyPeriodDTO(Integer id, String start, String end) {}

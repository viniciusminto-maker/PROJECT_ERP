package com.projecterp.ponto.dtos.timesheet;

/** An employee of the timesheet list. Old fields: pk -> id, nome -> name, cracha -> badge, empresa -> company, desligado -> dismissed. */
public record TimesheetEmployeeDTO(Integer id, String name, Long badge, String company, boolean dismissed) {}

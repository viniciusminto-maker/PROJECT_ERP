package com.projecterp.ponto.dtos.dashboard;

/** minutes and distinct days of an event for an employee in the period, and its estimated value (R$) */
public record DashboardTotalDTO(Integer employeeId, Integer eventId, int minutes, int days, double estimatedValue) {}

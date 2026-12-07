package com.projecterp.ponto.dtos.maintenance;

/** a person of one maintenance: previous and new value as stored */
public record MaintenanceHistoryDetailDTO(String name, String payrollCode, String from, String to) {}

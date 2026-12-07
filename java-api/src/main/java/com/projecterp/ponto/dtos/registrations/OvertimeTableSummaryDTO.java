package com.projecterp.ponto.dtos.registrations;

/** an overtime table in the list: type D (day) or N (night) */
public record OvertimeTableSummaryDTO(Integer id, Integer code, String description, String type) {}

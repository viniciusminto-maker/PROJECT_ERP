package com.projecterp.ponto.dtos.events;

/** a summary/payroll event (hs_tb_01101) */
public record SummaryDTO(Integer id, Integer code, String description, Boolean generatesSummary, Boolean payroll) {}

package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;

/** The new open period of the company and the message the screen shows (old { ok, periodo, mensagem }). */
public record PeriodResultDTO(PeriodDTO period, String message) {}

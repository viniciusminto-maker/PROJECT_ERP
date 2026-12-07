package com.projecterp.ponto.dtos.closure;

import java.time.LocalDate;

/*
 * Result of "undo the automatic settlement". Simulation (old { simulado: true, mes, n, pessoas }): simulated, month,
 * postings, employees. Done (old { mes, removidos, mensagem }): month, removed, message.
 */
public record UndoSettlementResultDTO(
        boolean simulated, LocalDate month, Integer postings, Integer employees, Integer removed, String message) {}

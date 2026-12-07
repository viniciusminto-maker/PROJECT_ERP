package com.projecterp.ponto.dtos.closure;

import java.util.List;

/*
 * Automatic summary at login (old { ok, executado, vencidas }).
 *
 * @param executed false when it already ran in the last 4 hours in this base (old executado)
 * @param expired companies whose open period already ended (old vencidas: id, nome, ini, fim)
 */
public record AutoClosureResultDTO(boolean executed, List<CompanyRefDTO> expired) {}

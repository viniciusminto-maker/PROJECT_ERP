package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/*
 * Closure history of a company (old { ok, empresa, natural, reaberto, itens }).
 *
 * @param natural the furthest open period already reached by a closure (old natural)
 * @param reopened the open period is before the natural one (old reaberto)
 */
public record ClosureHistoryDTO(CompanyRefDTO company, PeriodDTO natural, boolean reopened, List<Item> items) {

    /*
     * A closed period. Old fields: ini, fim, pessoas, gravado, fechadoEm, quitou, origem (sistema|legado),
     * bancoPessoas, aberto.
     *
     * @param source "system" (closed by this system, has a log line) or "legacy" (closed by the previous system)
     */
    public record Item(
            LocalDate start,
            LocalDate end,
            int employees,
            LocalDateTime savedAt,
            LocalDateTime closedAt,
            boolean settled,
            String source,
            int bankEmployees,
            boolean open) {}
}

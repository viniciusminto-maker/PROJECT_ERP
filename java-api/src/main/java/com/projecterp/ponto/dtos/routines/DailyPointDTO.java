package com.projecterp.ponto.dtos.routines;

import com.projecterp.ponto.dtos.timesheet.GridDTO;
import java.time.LocalDate;
import java.util.List;

/*
 * Routines -> daily point of a company: old { ok, dia, futuro, itens }. Each item: old pk, nome, cracha, departamento,
 * jaFechado, dia (the grid day) or erro.
 */
public record DailyPointDTO(LocalDate day, boolean future, List<Item> items) {
    public record Item(
            Integer id,
            String name,
            Long badge,
            String department,
            Boolean alreadyClosed,
            GridDTO.Day day,
            String error) {}
}

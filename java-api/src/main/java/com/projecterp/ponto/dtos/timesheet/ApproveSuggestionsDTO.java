package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Suggestions approved on the screen. Old fields: pk -> employeeId, justificativa -> justificationId, itens -> items
 * { data -> date, desconsiderar -> disregard (punch ids), incluir -> include }.
 */
public record ApproveSuggestionsDTO(
        Integer employeeId,
        Integer justificationId,
        @Valid @Size(max = 400, message = "Itens demais.") List<Item> items) {

    public record Item(
            LocalDate date,
            @Size(max = 50, message = "Itens demais.") List<Long> disregard,
            @Valid @Size(max = 50, message = "Itens demais.") List<PunchHourDTO> include) {}
}

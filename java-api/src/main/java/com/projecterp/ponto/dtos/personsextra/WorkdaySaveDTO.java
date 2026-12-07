package com.projecterp.ponto.dtos.personsextra;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * a validity of the workday to include or edit: type E (roster) or anything else = H (schedule), the schedule or roster,
 * start and end ("yyyy-mm-dd"; end empty = from start on). Without confirm, adjustments to the timeline answer 409
 * CONFIRMATION_REQUIRED with the preview.
 */
public record WorkdaySaveDTO(
        @Size(max = 1, message = "Tipo inválido.") String type,
        @Positive(message = "Horário inválido.") Integer scheduleId,
        @Positive(message = "Escala inválida.") Integer rosterId,
        @Size(max = 10, message = "Data inválida.") String start,
        @Size(max = 10, message = "Data final inválida.") String end,
        Boolean confirm) {

    public boolean roster() {
        return "E".equals(type);
    }
}

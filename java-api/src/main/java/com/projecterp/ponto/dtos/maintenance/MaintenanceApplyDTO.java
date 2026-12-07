package com.projecterp.ponto.dtos.maintenance;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * a general maintenance: the option (Saturno code), the persons and the new value. value is text: a registration id
 * (reference/workday options), a category 0-3, "HH:MM" (minutes options), true/false, a percentage or an amount ("1.234,56"
 * accepted). since = "yyyy-mm-dd" from when a schedule/roster is valid; type/start/end/justificationId/notes = the
 * situation launched (options 26 and 27).
 */
public record MaintenanceApplyDTO(
        @NotNull(message = "Escolha o que alterar.") Integer option,
        @NotEmpty(message = "Marque pelo menos um colaborador.")
                @Size(max = 10000, message = "Colaboradores demais numa manutenção só.")
                List<Integer> personIds,
        @Size(max = 100, message = "Valor inválido.") String value,
        @Size(max = 10, message = "Data inválida.") String since,
        @Size(max = 40, message = "Tipo inválido.") String type,
        @Size(max = 10, message = "Data inválida.") String start,
        @Size(max = 10, message = "Data inválida.") String end,
        @PositiveOrZero(message = "Justificativa inválida.") Integer justificationId,
        @Size(max = 2000, message = "Observação grande demais.") String notes) {}

package com.projecterp.ponto.dtos.personsextra;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * vacation, leave or dismissal of a person: type (one of the stored situation types), start and end "yyyy-mm-dd" (a
 * dismissal has only the end), the justification (0/empty = none) and notes (kept with up to 200 characters)
 */
public record SituationSaveDTO(
        @Size(max = 40, message = "Tipo inválido.") String type,
        @Size(max = 10, message = "Data inválida.") String start,
        @Size(max = 10, message = "Data inválida.") String end,
        @PositiveOrZero(message = "Justificativa inválida.") Integer justificationId,
        @Size(max = 2000, message = "Observação grande demais.") String notes) {}

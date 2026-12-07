package com.projecterp.ponto.dtos.closure;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;

/*
 * Body of "undo the automatic settlement" (old { empresa, fim, simular }).
 *
 * @param end a day of the month to undo (old fim); empty = the month of the previous period
 * @param simulate only count what would be removed (old simular)
 */
public record UndoSettlementDTO(
        @NotNull(message = "Informe a empresa.") @Positive(message = "Empresa inválida.") Integer companyId,
        LocalDate end,
        Boolean simulate) {}

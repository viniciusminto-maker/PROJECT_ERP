package com.projecterp.ponto.dtos.personsextra;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Arrays;
import java.util.List;

/**
 * create (no id) or update (with id) a late/overtime tolerance: code, description (kept with up to 100 characters) and,
 * per field (entry, break, exit, daily), the minutes (0 to 240; empty = not used) and whether they are deducted
 */
public record ToleranceSaveDTO(
        @Positive(message = "Tolerância inválida.") Integer id,
        @NotNull(message = "Informe o código da tolerância.") @Positive(message = "Informe o código da tolerância.")
                Integer code,
        @NotBlank(message = "Informe a descrição da tolerância.") String description,
        @Min(value = 0, message = TOLERANCE_RANGE) @Max(value = 240, message = TOLERANCE_RANGE) Integer entryMinutes,
        Boolean entryDeduct,
        @Min(value = 0, message = TOLERANCE_RANGE) @Max(value = 240, message = TOLERANCE_RANGE) Integer breakMinutes,
        Boolean breakDeduct,
        @Min(value = 0, message = TOLERANCE_RANGE) @Max(value = 240, message = TOLERANCE_RANGE) Integer exitMinutes,
        Boolean exitDeduct,
        @Min(value = 0, message = TOLERANCE_RANGE) @Max(value = 240, message = TOLERANCE_RANGE) Integer dailyMinutes,
        Boolean dailyDeduct) {

    public static final String TOLERANCE_RANGE = "As tolerâncias devem ficar entre 0 e 240 minutos.";

    /** minutes in the field order: entry, break, exit, daily */
    public List<Integer> minutes() {
        return Arrays.asList(entryMinutes, breakMinutes, exitMinutes, dailyMinutes);
    }

    /** deduct flags in the field order */
    public List<Boolean> deducts() {
        return List.of(
                Boolean.TRUE.equals(entryDeduct),
                Boolean.TRUE.equals(breakDeduct),
                Boolean.TRUE.equals(exitDeduct),
                Boolean.TRUE.equals(dailyDeduct));
    }
}

package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.constraints.Size;

/**
 * the PPE settings; an empty text goes back to the default text, caAlertDays 1..365 (default 30), replacementAlertDays
 * 0..90 (default 7)
 */
public record SettingsSaveDTO(
        @Size(max = 20000, message = "Texto grande demais.") String deliveryText,
        @Size(max = 20000, message = "Texto grande demais.") String returnText,
        @Size(max = 20000, message = "Texto grande demais.") String transferText,
        @Size(max = 20000, message = "Texto grande demais.") String disposalText,
        Integer caAlertDays,
        Integer replacementAlertDays,
        Boolean blocksWithoutStock) {}

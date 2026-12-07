package com.projecterp.ponto.dtos.ppe;

/** the PPE settings of the tenant: term texts ({EMPRESA}, {ORIGEM}, {DESTINO}), alert days and the stock lock */
public record PpeSettingsDTO(
        String deliveryText,
        String returnText,
        String transferText,
        String disposalText,
        int caAlertDays,
        int replacementAlertDays,
        boolean blocksWithoutStock) {}

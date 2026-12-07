package com.projecterp.ponto.dtos.nr1;

import java.time.OffsetDateTime;
import tools.jackson.databind.JsonNode;

/**
 * what happened to one reading: saved with its numbers, or not saved and why (reason, PT-BR: "NR-1 desligado para a
 * empresa", "leitura incompleta")
 */
public record Nr1ReadingResultDTO(
        boolean saved,
        String reason,
        Integer id,
        OffsetDateTime punchedAt,
        Double serenity,
        Double discomfort,
        Double stability,
        JsonNode frame,
        String band,
        String color) {

    public static Nr1ReadingResultDTO notSaved(String reason) {
        return new Nr1ReadingResultDTO(false, reason, null, null, null, null, null, null, null, null);
    }
}

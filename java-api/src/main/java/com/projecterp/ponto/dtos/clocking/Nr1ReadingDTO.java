package com.projecterp.ponto.dtos.clocking;

import tools.jackson.databind.JsonNode;

/*
 * NR-1 reading saved with the punch (old nr1: id, dtMarc, serenidade, desconforto, estabilidade, quadro, faixa, cor).
 * Only numbers, never the photo; null when the company has NR-1 off or the reading is incomplete.
 */
public record Nr1ReadingDTO(
        Long id,
        String punchTime,
        Double serenity,
        Double discomfort,
        JsonNode stability,
        JsonNode board,
        String band,
        String color) {}

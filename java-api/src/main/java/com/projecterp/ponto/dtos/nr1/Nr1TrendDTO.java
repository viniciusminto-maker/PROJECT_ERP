package com.projecterp.ponto.dtos.nr1;

import com.projecterp.ponto.enums.Nr1TrendState;

/**
 * trend of the index: the average of the last days (window of 2 to 3) against the days before
 *
 * @param change points of difference (null without enough history)
 * @param label text of the screen (PT-BR): "queda de 9 pontos", "ganho de 8.5 pontos", "estável"...
 */
public record Nr1TrendDTO(
        Double change,
        Nr1TrendState state,
        String label,
        Double recentAverage,
        Double previousAverage,
        Integer window) {}

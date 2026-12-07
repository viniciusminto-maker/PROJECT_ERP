package com.projecterp.ponto.dtos.nr1;

/**
 * the team summary of the monitor: people and readings, the average index with its band, the stability of the last
 * day, how many are in observation (level 3+), favorable (level 0), worsening and improving, and the team trend
 */
public record Nr1SummaryDTO(
        int people,
        int readings,
        Double index,
        String band,
        String color,
        Integer level,
        String advice,
        Double stability,
        int inObservation,
        int favorable,
        int worsening,
        int improving,
        Double teamTrend,
        String lastDay) {}

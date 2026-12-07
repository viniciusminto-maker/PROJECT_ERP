package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/**
 * a day of a person: the day index (unrounded) with its band, the average and worst serenity, the stability and the
 * readings of the day
 */
public record Nr1DayDTO(
        String day,
        double index,
        Double average,
        Double worst,
        Double stability,
        List<Nr1DayReadingDTO> readings,
        String band,
        String color,
        int level,
        String advice,
        Double discomfort) {}

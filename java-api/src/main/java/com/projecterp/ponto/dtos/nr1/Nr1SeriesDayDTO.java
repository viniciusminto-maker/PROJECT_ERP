package com.projecterp.ponto.dtos.nr1;

/** a day of the team series: people with reading, average, median, worst and best index, stability and counters */
public record Nr1SeriesDayDTO(
        String day,
        int people,
        Double average,
        Double median,
        Double worst,
        Double best,
        Double stability,
        int alert,
        int favorable,
        int readings) {}

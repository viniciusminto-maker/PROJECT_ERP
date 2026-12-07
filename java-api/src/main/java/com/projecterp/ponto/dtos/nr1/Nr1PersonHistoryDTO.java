package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/**
 * the NR-1 history of one employee (master only): period, notice, ruler, window, the person (id, name, badge), the
 * accumulated index with its band and trend, the days and the number of readings (index fields null without readings)
 */
public record Nr1PersonHistoryDTO(
        String from,
        String to,
        String warning,
        Nr1ParametersDTO parameters,
        List<Nr1BandDTO> bands,
        Nr1WindowDTO window,
        Nr1PersonRefDTO person,
        Double index,
        String band,
        String color,
        Integer level,
        String advice,
        Nr1TrendDTO trend,
        List<Nr1DayDTO> days,
        int totalReadings) {}

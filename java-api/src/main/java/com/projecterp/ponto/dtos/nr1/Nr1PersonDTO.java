package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/**
 * a person in the monitor: registration (name, badge, company, department, job title, dismissed), the accumulated index
 * with its band, the trend, the days of the 30-day memory, counters and the stability of the last day
 */
public record Nr1PersonDTO(
        int personId,
        String name,
        Long badge,
        Integer companyId,
        String companyName,
        Integer departmentId,
        String departmentName,
        Integer jobTitleId,
        String jobTitleName,
        boolean dismissed,
        Double index,
        String band,
        String color,
        int level,
        String advice,
        Nr1TrendDTO trend,
        List<Nr1DayDTO> days,
        int totalReadings,
        String lastDay,
        Double stability,
        int daysToObserve,
        int daysBelow80) {}

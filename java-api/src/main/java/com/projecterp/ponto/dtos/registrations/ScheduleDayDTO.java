package com.projecterp.ponto.dtos.registrations;

/**
 * a day of a schedule. type: workday | weeklyRest | compensated | free. Each time is "HH:MM" and its *Day is the day of
 * the workday it falls on (1, 2 or 3).
 */
public record ScheduleDayDTO(
        Integer index,
        String name,
        String type,
        String workedHours,
        String deductedHours,
        Boolean flexible,
        Boolean breakA,
        Boolean breakB,
        Boolean art71,
        String start,
        Integer startDay,
        String mealStart,
        Integer mealStartDay,
        String mealEnd,
        Integer mealEndDay,
        String end,
        Integer endDay,
        String dayRollover,
        Integer dayRolloverDay,
        String flexibleStart,
        Integer flexibleStartDay,
        String flexibleEnd,
        Integer flexibleEndDay,
        String breakAStart,
        Integer breakAStartDay,
        String breakAEnd,
        Integer breakAEndDay,
        String breakBStart,
        Integer breakBStartDay,
        String breakBEnd,
        Integer breakBEndDay) {}

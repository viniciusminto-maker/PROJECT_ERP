package com.projecterp.ponto.dtos.registrations;

/**
 * tab "Mensal": vacation and leave type (M monthly / P proportional), cascade (M / S), hourly calculation (H / A) and
 * the weekly rest tolerances ("HH:MM"); weeklyRestDiscountAll: in a week with more than one weekly rest day (schedule
 * with extra weekly rest days), an absence above the tolerance deducts all of them (true) or only one (false/null, as
 * always)
 */
public record ParameterMonthlyDTO(
        String vacationType,
        String leaveType,
        String cascadeType,
        String hourlyCalculation,
        String weeklyRestDayOffTolerance,
        String weeklyRestHolidayTolerance,
        Boolean weeklyRestDiscountAll) {}

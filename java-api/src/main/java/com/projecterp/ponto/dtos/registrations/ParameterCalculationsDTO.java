package com.projecterp.ponto.dtos.registrations;

/**
 * tab "Cálculos" of a parameter: options (null = never configured), times "HH:MM", the overtime type (entryDay |
 * punchDay | wholeFreeDay), the night premium rules and the overtime tables in use
 */
public record ParameterCalculationsDTO(
        Boolean freeDayBreakTracking,
        Boolean preCalculationFm,
        Boolean fullBreakPayment,
        Boolean automaticBreak,
        Boolean nightPremiumOnOvertime,
        Boolean nightPremiumDeductsBreak,
        Boolean nightPremiumUntilWorkdayEnd,
        Boolean nightPremiumToleranceAtEnds,
        Boolean workedWeeklyRest,
        Boolean rest11h,
        Boolean rest35h,
        String cltBreakDeductionAbove,
        String freeDayMinimum,
        String freeDayBreakAboveA,
        String freeDayBreakDeductA,
        String freeDayBreakAboveB,
        String freeDayBreakDeductB,
        String nightPremiumStart,
        String nightPremiumEnd,
        String nightPremiumTolerance,
        String overtimeType,
        Integer nightPremiumBreakDeductionType,
        Integer nightPremiumWorkdayEndLimitHour,
        Integer rest35hCondition,
        Integer dayOvertimeTableId,
        Integer nightOvertimeTableId) {}

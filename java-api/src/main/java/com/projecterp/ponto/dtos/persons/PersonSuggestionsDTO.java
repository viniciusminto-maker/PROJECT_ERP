package com.projecterp.ponto.dtos.persons;

/** defaults of a new person: the most used code of each list, the next free badge, monthly hours and area code */
public record PersonSuggestionsDTO(
        String companyCode,
        String departmentCode,
        String costCenterCode,
        String jobTitleCode,
        String scheduleCode,
        String parameterCode,
        String calendarCode,
        String lateToleranceCode,
        String overtimeToleranceCode,
        String badge,
        String payrollCode,
        long monthlyHours,
        String phoneAreaCode,
        String mobileAreaCode) {}

package com.projecterp.ponto.dtos.persons;

import java.math.BigDecimal;

/**
 * a person for the edit form: the linked registrations go by CODE (as text), dates as yyyy-mm-dd ("" when empty),
 * monthlyHours in hours (2 decimals), cpf = the last 11 digits and linkNumber = the double-link number ("" when none)
 */
public record PersonDetailDTO(
        Integer id,
        String name,
        String badge,
        String payrollCode,
        String pis,
        String companyCode,
        String departmentCode,
        String costCenterCode,
        String jobTitleCode,
        String scheduleCode,
        String parameterCode,
        String calendarCode,
        String lateToleranceCode,
        String overtimeToleranceCode,
        String locationCode,
        String admissionDate,
        BigDecimal salary,
        int category,
        Double monthlyHours,
        String birthDate,
        String cpf,
        String linkNumber,
        String sex,
        String phoneAreaCode,
        String phone,
        String mobileAreaCode,
        String mobile,
        String email,
        boolean unhealthy,
        boolean hazardous,
        boolean dualLink) {}

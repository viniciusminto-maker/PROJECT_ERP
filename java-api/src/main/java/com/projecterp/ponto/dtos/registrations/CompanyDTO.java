package com.projecterp.ponto.dtos.registrations;

import java.time.LocalDate;

/**
 * a company as the screen shows it (hs_tb_01050). activeEmployeeCount only in the list (null in the detail).
 */
public record CompanyDTO(
        Integer id,
        Integer code,
        String legalName,
        String tradeName,
        String documentType,
        String document,
        String cei,
        String caepf,
        String cno,
        String stateRegistration,
        String zipCode,
        String address,
        String number,
        String complement,
        String district,
        Integer cityId,
        String city,
        String state,
        String phone,
        String hourBankReceiptMessage,
        LocalDate periodStart,
        LocalDate periodEnd,
        boolean hasLogo,
        Long activeEmployeeCount) {}

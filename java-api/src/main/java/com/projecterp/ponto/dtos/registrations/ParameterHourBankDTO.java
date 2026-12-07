package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * tab "Banco de horas": transfers, percentages (null = none), limits ("HH:MM", up to 99999:59), tolerance in minutes,
 * customization (A automatic / H progressive, which needs cycleStart), validity (number + A/M/D), accounting (P / D /
 * null) and the credit and debit rules
 */
public record ParameterHourBankDTO(
        Boolean transferCredit,
        Boolean transferDebit,
        BigDecimal creditPercentage,
        BigDecimal debitPercentage,
        String creditLimit,
        String debitLimit,
        Integer tolerance,
        String customization,
        LocalDate cycleStart,
        Integer creditValidity,
        String creditValidityType,
        Integer debitValidity,
        String debitValidityType,
        String accountingType,
        @Valid @Size(max = 200, message = "Regras de crédito demais.") List<HourBankRuleDTO> credits,
        @Valid @Size(max = 200, message = "Regras de débito demais.") List<HourBankRuleDTO> debits) {}

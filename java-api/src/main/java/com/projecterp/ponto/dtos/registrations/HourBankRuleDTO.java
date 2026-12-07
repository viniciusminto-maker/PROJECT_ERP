package com.projecterp.ponto.dtos.registrations;

import java.math.BigDecimal;

/** an hour bank rule: type C (credit) / D (debit), origin, percentage, destination, excess */
public record HourBankRuleDTO(
        String type,
        EventRefDTO origin,
        BigDecimal percentage,
        EventRefDTO destination,
        EventRefDTO excess,
        Boolean showPercentage) {}

package com.projecterp.ponto.dtos.registrations;

import java.math.BigDecimal;

/** overtime percentages sent by the wizard */
public record SimplePercentagesInputDTO(BigDecimal weekdays, BigDecimal saturday, BigDecimal sunday) {}

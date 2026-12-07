package com.projecterp.ponto.dtos.events;

import java.math.BigDecimal;

/** an event of the list with its nature, sign and the summary/payroll event it goes to */
public record EventItemDTO(
        Integer id,
        Integer code,
        String description,
        BigDecimal factor,
        String category,
        String sign,
        Integer summaryCode,
        String summary,
        Boolean payroll,
        Boolean generatesSummary) {}

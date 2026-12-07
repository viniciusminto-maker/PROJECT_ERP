package com.projecterp.ponto.dtos.ppe;

import java.math.BigDecimal;

/** a stock entry line; unitPrice above zero updates the material's unit price (entries only) */
public record StockEntryItemDTO(Integer materialId, Integer quantity, BigDecimal unitPrice) {}

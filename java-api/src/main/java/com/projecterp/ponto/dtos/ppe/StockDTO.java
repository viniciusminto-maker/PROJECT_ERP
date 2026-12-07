package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** stock of the materials and the last 60 transactions */
public record StockDTO(List<StockItemDTO> items, List<StockTransactionDTO> transactions) {}

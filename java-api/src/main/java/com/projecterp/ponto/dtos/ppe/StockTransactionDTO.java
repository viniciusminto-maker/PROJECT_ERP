package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/**
 * a stock transaction
 *
 * @param type DELIVERY, RETURN, DISPOSAL, TRANSFER_IN, TRANSFER_OUT, STOCK_IN, ADJUSTMENT or INVENTORY
 */
public record StockTransactionDTO(
        OffsetDateTime happenedAt,
        String type,
        int quantity,
        String warehouse,
        String destinationWarehouse,
        String user,
        String notes,
        Integer movementId,
        String description) {}

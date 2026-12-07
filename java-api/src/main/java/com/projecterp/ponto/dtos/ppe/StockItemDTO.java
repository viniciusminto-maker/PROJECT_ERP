package com.projecterp.ponto.dtos.ppe;

import com.projecterp.ponto.enums.PpeMaterialType;

/**
 * stock of an active material that controls stock
 *
 * @param quantity in the warehouse asked (all warehouses without one)
 * @param byWarehouse "1: 5 · 2: 3" (warehouses with a quantity other than zero)
 */
public record StockItemDTO(
        int id,
        String code,
        String description,
        String caNumber,
        int minimumStock,
        PpeMaterialType type,
        boolean hasPhoto,
        int quantity,
        String byWarehouse) {}

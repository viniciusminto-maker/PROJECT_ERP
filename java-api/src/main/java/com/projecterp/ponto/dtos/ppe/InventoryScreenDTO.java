package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** the inventory screen of a warehouse */
public record InventoryScreenDTO(String warehouse, List<InventoryItemDTO> items, List<InventoryHistoryDTO> history) {}

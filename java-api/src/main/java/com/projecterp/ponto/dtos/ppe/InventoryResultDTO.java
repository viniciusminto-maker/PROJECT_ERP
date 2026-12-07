package com.projecterp.ponto.dtos.ppe;

/** @param duplicate the offlineId had already been received (divergentCount null) */
public record InventoryResultDTO(Integer id, String code, Integer divergentCount, boolean duplicate, String message) {}

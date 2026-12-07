package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** warehouses and reasons in the offline package */
public record OfflineSupportDTO(List<WarehouseDTO> warehouses, List<ReasonDTO> reasons) {}

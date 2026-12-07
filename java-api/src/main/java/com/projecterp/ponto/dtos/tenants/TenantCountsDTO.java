package com.projecterp.ponto.dtos.tenants;

import java.util.List;

/** the monitor of every tenant and the total of active employees */
public record TenantCountsDTO(List<TenantCountDTO> items, int totalActiveEmployees) {}

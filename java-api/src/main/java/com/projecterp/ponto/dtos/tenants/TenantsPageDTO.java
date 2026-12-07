package com.projecterp.ponto.dtos.tenants;

import java.util.List;

/** the tenants and the template tenant new ones copy the configuration from */
public record TenantsPageDTO(String templateTenant, List<TenantDTO> items) {}

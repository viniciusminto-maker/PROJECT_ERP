package com.projecterp.ponto.dtos.tenants;

/** a configured tenant: fixed ones come from the server configuration, the others from tenants_api */
public record TenantDTO(String id, String label, String database, String schema, boolean fixed) {}

package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** the tenant a master wants to work in */
public record SwitchTenantRequestDTO(@Size(max = 50, message = "Base não encontrada.") String tenant) {}

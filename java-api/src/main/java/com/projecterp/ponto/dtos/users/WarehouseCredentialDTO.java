package com.projecterp.ponto.dtos.users;

import java.time.OffsetDateTime;

/** the warehouse credential (sent in X-Almox by the offline app) and when it expires */
public record WarehouseCredentialDTO(String credential, OffsetDateTime expiresAt) {}

package com.projecterp.ponto.dtos.devices;

import java.time.LocalDateTime;
import java.util.List;

/** a paired device; companyIds = companies whose faces it receives (empty = every company of the tenant) */
public record DeviceDTO(
        Integer id,
        String name,
        String tenant,
        String location,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime lastUsedAt,
        List<Integer> companyIds) {}

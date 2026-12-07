package com.projecterp.ponto.dtos.tenants;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Progress of a tenant creation (in the background; kept in memory: a restart loses it).
 *
 * @param status running, done or error
 * @param startedAt epoch milliseconds
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TenantJobDTO(
        String id,
        String tenant,
        String schema,
        String origin,
        String status,
        String stage,
        List<TenantJobStepDTO> steps,
        long startedAt,
        List<String> warnings) {}

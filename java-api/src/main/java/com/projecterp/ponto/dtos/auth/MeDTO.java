package com.projecterp.ponto.dtos.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Who is calling.
 *
 * @param deviceName the device name (devices only, null for a session)
 * @param companyIds companies the caller reaches; null = every company
 * @param publicBaseUrl the https address of the server, for a device paired by http in the local network (devices only)
 * @param tenants every tenant (master only)
 */
public record MeDTO(
        String tenant,
        String companyName,
        String username,
        boolean device,
        boolean master,
        boolean passwordExpired,
        String deviceName,
        List<Integer> companyIds,
        boolean manageUsers,
        String publicBaseUrl,
        @JsonInclude(JsonInclude.Include.NON_NULL) List<TenantInfo> tenants) {}

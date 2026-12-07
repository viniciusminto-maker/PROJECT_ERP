package com.projecterp.ponto.dtos.tenants;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/** monitor of a tenant: users, devices, employees, companies and the last punch; error = the tenant did not answer */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TenantCountDTO(
        String id,
        int users,
        int devices,
        Integer activeEmployees,
        Integer dismissedEmployees,
        Integer employeesWithFace,
        Integer companies,
        LocalDateTime lastPunchAt,
        String error) {}

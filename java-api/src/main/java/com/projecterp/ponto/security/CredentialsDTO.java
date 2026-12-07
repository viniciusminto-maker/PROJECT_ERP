package com.projecterp.ponto.security;

import java.util.List;
import java.util.Set;

/**
 * Who is calling, filled ONLY by the authentication filter from the session, device or warehouse credential (never from
 * a parameter, header or body chosen by the client). The tenant and its schema drive the data source and the jOOQ
 * schema mapping (TenantDsl).
 *
 * @param login session login, "device:<name>" for a device
 * @param tenant tenant id (acme, empresa2, the ones in tenants_api)
 * @param schema database schema of the tenant
 * @param companyIds companies the caller may reach; null = every company of the tenant
 * @param employeeIds employees covered by a valid X-Colaborador credential (devices; empty for sessions); null = not
 *     enforced (EMPLOYEE_CREDENTIAL_MODE=aviso and the old app sent none)
 */
public record CredentialsDTO(
        Long sessionId,
        Long userId,
        String login,
        String tenant,
        String schema,
        List<Integer> companyIds,
        boolean master,
        boolean device,
        Long deviceId,
        Set<Long> employeeIds,
        Set<String> roles,
        String clientIp) {

    /** false when the caller is restricted to some companies and this one is not among them */
    public boolean canReachCompany(Integer companyId) {
        return companyIds == null || companyId != null && companyIds.contains(companyId);
    }
}

package com.projecterp.ponto.dtos.nr1;

import java.util.List;

/**
 * a group of tenants that share the same database/schema, with its companies
 *
 * @param id the first tenant of the group (the one the PUT uses)
 * @param database "database / schema"
 * @param current the caller's tenant is in this group
 * @param error set when the database could not be read (companies is then empty)
 */
public record Nr1KeyTenantDTO(
        String id,
        List<String> ids,
        String name,
        String database,
        boolean current,
        List<Nr1KeyCompanyDTO> companies,
        String error) {}

package com.projecterp.ponto.dtos.tenants;

import jakarta.validation.constraints.Size;

/**
 * A new tenant: id (3-30, a-z/0-9/_), the client's name, schema (default projecterp_&lt;id&gt;), the Saturno database to import
 * (origin, optional) and its server, and whether to create the sample data (only without origin; default true).
 */
public record TenantCreateDTO(
        @Size(max = 30, message = "Identificador inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).")
                String id,
        @Size(max = 300, message = "Nome grande demais.") String label,
        @Size(max = 30, message = "Nome de schema inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).")
                String schema,
        @Size(max = 100, message = "Banco de origem inválido.") String origin,
        @Size(max = 120, message = "Nome de servidor inválido.") String server,
        Boolean sample) {}

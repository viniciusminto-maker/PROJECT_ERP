package com.projecterp.ponto.dtos.nr1;

import java.time.OffsetDateTime;

/**
 * a company in the all-tenants NR-1 screen: its key, the responsible person (CPF masked), active employees, registered
 * faces, NR-1 readings (count and the last one) and today's punches
 */
public record Nr1KeyCompanyDTO(
        int id,
        int code,
        String name,
        boolean active,
        String legalBasis,
        OffsetDateTime changedAt,
        String changedBy,
        String responsibleName,
        String responsibleCpf,
        int employees,
        int faces,
        int readings,
        OffsetDateTime lastReading,
        int punchesToday) {}

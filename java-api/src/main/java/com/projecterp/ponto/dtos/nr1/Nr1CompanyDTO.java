package com.projecterp.ponto.dtos.nr1;

import java.time.OffsetDateTime;

/** the NR-1 key of a company of the session's tenant (off when it was never switched on) */
public record Nr1CompanyDTO(
        int id, String name, boolean active, String legalBasis, OffsetDateTime changedAt, String changedBy) {}

package com.projecterp.ponto.dtos.ppe;

import java.time.OffsetDateTime;

/** a materials manager; grantedBy = login that made them manager */
public record ManagerDTO(int personId, String name, Long badge, OffsetDateTime since, String grantedBy) {}

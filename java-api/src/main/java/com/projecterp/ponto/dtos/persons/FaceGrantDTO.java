package com.projecterp.ponto.dtos.persons;

import java.time.LocalDateTime;

/** the grant for registering faces offline in the app (30 days) */
public record FaceGrantDTO(String grant, LocalDateTime expiresAt) {}

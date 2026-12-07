package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** refresh: the refresh token (empty = the panel's refresh cookie) */
public record RefreshRequestDTO(@Size(max = 200, message = "refreshToken inválido.") String refreshToken) {}

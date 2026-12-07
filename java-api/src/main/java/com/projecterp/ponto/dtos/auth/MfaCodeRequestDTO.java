package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** the 6-digit code shown by the authenticator app */
public record MfaCodeRequestDTO(@Size(max = 10, message = "Código inválido.") String code) {}

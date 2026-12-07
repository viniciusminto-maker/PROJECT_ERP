package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** starting the enrollment asks the password again */
public record MfaStartRequestDTO(@Size(max = 200, message = "Senha grande demais.") String password) {}

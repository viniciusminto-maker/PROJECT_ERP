package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** turning the authenticator off asks the password and a current code */
public record MfaDisableRequestDTO(
        @Size(max = 200, message = "Senha grande demais.") String password,
        @Size(max = 10, message = "Código inválido.") String code) {}

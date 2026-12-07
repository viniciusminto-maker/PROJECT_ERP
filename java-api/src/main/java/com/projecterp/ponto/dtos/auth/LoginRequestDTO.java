package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** login: user and password (required), the authenticator code when MFA is on, the tenant a master wants to enter */
public record LoginRequestDTO(
        @Size(max = 100, message = "Usuário grande demais.") String username,
        @Size(max = 200, message = "Senha grande demais.") String password,
        @Size(max = 50, message = "Base inválida.") String tenantHint,
        @Size(max = 10, message = "Código inválido.") String code) {}

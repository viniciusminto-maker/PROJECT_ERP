package com.projecterp.ponto.dtos.auth;

import jakarta.validation.constraints.Size;

/** the user's own password change */
public record ChangePasswordRequestDTO(
        @Size(max = 200, message = "Senha grande demais.") String currentPassword,
        @Size(max = 200, message = "Senha grande demais.") String newPassword) {}

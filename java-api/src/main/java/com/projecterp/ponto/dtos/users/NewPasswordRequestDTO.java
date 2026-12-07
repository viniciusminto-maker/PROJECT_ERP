package com.projecterp.ponto.dtos.users;

import jakarta.validation.constraints.Size;

/** a temporary password for someone else; myPassword = re-authentication of whoever is not an administrator */
public record NewPasswordRequestDTO(
        @Size(max = 200, message = "Senha grande demais.") String password,
        @Size(max = 200, message = "Senha grande demais.") String myPassword) {}

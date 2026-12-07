package com.projecterp.ponto.dtos.users;

import jakarta.validation.constraints.Size;

/** the token of the device (QR) where the offline warehouse app will run */
public record WarehouseCredentialRequestDTO(@Size(max = 200, message = "Aparelho inválido.") String deviceToken) {}

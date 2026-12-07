package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.constraints.Size;

/** create or update (same code) of a warehouse; the code is cut to 30 and the name to 120 characters */
public record WarehouseSaveDTO(
        @Size(max = 200, message = "Código grande demais.") String code,
        @Size(max = 1000, message = "Nome grande demais.") String description,
        Boolean active) {}

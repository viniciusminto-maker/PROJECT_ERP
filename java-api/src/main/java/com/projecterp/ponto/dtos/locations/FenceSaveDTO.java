package com.projecterp.ponto.dtos.locations;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * creates (no id) or saves (id) a virtual fence: center (lat -90..90, lng -180..180), radius in meters (positive, no
 * upper limit), name (kept with up to 80 characters) and active (default true)
 */
public record FenceSaveDTO(
        @Positive(message = "Cerca inválida.") Integer id,
        Double lat,
        Double lng,
        Double radius,
        @Size(max = 500, message = "Nome grande demais.") String name,
        Boolean active) {}

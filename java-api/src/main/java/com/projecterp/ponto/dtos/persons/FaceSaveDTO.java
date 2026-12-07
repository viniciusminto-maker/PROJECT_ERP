package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * the face photo (base64, with or without "data:") and its descriptors (128 numbers each; up to 16 kept). force = save
 * even when the face looks like someone else's (twins).
 */
public record FaceSaveDTO(
        @NotBlank(message = "Envie a foto do rosto.") @Size(max = 20_000_000, message = "Foto grande demais.")
                String imageBase64,
        @Size(max = 64, message = "Amostras demais.") List<List<Double>> descriptors,
        @Size(max = 256, message = "Amostra inválida.") List<Double> descriptor,
        Boolean force) {}

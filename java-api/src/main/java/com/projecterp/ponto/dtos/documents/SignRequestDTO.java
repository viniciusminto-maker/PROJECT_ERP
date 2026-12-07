package com.projecterp.ponto.dtos.documents;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Signature in the app: the drawn signature (data URL image/png), the photo taken now (data URL image/jpeg), the face
 * descriptor of that photo (128 numbers), optionally where and on which device.
 */
public record SignRequestDTO(
        @NotNull(message = "Colaborador obrigatório.") @Positive(message = "Colaborador inválido.") Integer personId,
        @Size(max = 4_000_000, message = "Imagem grande demais.") String signature,
        @Size(max = 8_000_000, message = "Imagem grande demais.") String photo,
        @Size(max = 1000, message = "Descritor inválido.") List<Double> descriptor,
        @Valid GeoDTO geo,
        @Size(max = 500, message = "Nome do aparelho grande demais.") String device) {}

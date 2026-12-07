package com.projecterp.ponto.dtos.tenants;

import jakarta.validation.constraints.Size;

/** a file sent in the body: name, media type and the content in base64 (a "data:" prefix is accepted) */
public record AttachmentDTO(
        @Size(max = 300, message = "Nome do anexo grande demais.") String name,
        @Size(max = 100, message = "Tipo do anexo inválido.") String type,
        String base64) {}

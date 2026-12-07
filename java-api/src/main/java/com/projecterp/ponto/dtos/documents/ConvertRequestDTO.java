package com.projecterp.ponto.dtos.documents;

import jakarta.validation.constraints.Size;

/**
 * A file to convert (preview on the publish screen) or to publish: either HTML typed in the screen or a file in base64
 * (PDF, Word .docx, JPG, PNG or HTML; up to 15 MB) with its name (the extension decides the type).
 */
public record ConvertRequestDTO(
        @Size(max = 25_000_000, message = "Conteúdo grande demais.") String html,
        @Size(max = 25_000_000, message = "Arquivo muito grande (máximo 15 MB).") String base64,
        @Size(max = 255, message = "Nome de arquivo grande demais.") String fileName) {}

package com.projecterp.ponto.dtos.documents;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** a document to publish for the employees to sign in the app (the file fields are the ones of ConvertRequestDTO) */
public record PublishRequestDTO(
        @Size(max = 1000, message = "Título grande demais.") String title,
        @Size(max = 5000, message = "Descrição grande demais.") String description,
        @Size(max = 100_000, message = "Colaboradores demais.") List<Integer> personIds,
        @Valid PositionDTO position,
        @Pattern(regexp = "manual|closure", message = "Origem inválida.") String source,
        @Size(max = 25_000_000, message = "Conteúdo grande demais.") String html,
        @Size(max = 25_000_000, message = "Arquivo muito grande (máximo 15 MB).") String base64,
        @Size(max = 255, message = "Nome de arquivo grande demais.") String fileName,
        LocalDate periodStart,
        LocalDate periodEnd,
        Integer companyId) {

    public ConvertRequestDTO file() {
        return new ConvertRequestDTO(html, base64, fileName);
    }
}

package com.projecterp.ponto.dtos.ppe;

import jakarta.validation.constraints.Size;
import java.util.List;

/** terms of several completed movements: one PDF (format "pdf") or a ZIP with one PDF each (default) */
public record TermsRequestDTO(
        @Size(max = 5000, message = "Movimentos demais.") List<Integer> ids,
        @Size(max = 10, message = "Formato inválido.") String format) {

    public List<Integer> idsOrEmpty() {
        return ids == null ? List.of() : ids;
    }
}

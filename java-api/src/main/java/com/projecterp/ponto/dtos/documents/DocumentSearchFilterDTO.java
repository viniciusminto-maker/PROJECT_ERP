package com.projecterp.ponto.dtos.documents;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Search of the employees' copies. person: badge or payroll code (digits) or part of the name (accents ignored);
 * document: part of the title; status signed|pending; source manual|closure; from/to: "yyyy-mm-dd" against the period
 * (or the publication date). Invalid dates are ignored, as before.
 */
public record DocumentSearchFilterDTO(
        @Size(max = 200, message = "Busca grande demais.") String person,
        Integer companyId,
        Integer departmentId,
        Integer jobTitleId,
        @Size(max = 200, message = "Busca grande demais.") String document,
        @Pattern(regexp = "signed|pending|", message = "Situação inválida.") String status,
        @Pattern(regexp = "manual|closure|", message = "Origem inválida.") String source,
        @Size(max = 10, message = "Data inválida.") String from,
        @Size(max = 10, message = "Data inválida.") String to) {

    public static DocumentSearchFilterDTO empty() {
        return new DocumentSearchFilterDTO(null, null, null, null, null, null, null, null, null);
    }
}

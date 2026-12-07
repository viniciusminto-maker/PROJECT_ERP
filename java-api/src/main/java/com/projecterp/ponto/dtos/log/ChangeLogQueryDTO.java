package com.projecterp.ponto.dtos.log;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Query of the change log screen and of its CSV (the same filters, bound with @ModelAttribute from the query string).
 *
 * @param page page of 100 rows, from 1 (ignored by the CSV)
 */
public record ChangeLogQueryDTO(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @Size(max = 40, message = "Módulo inválido.") String module,
        @Size(max = 40, message = "Ação inválida.") String action,
        @Size(max = 120, message = "Usuário inválido.") String user,
        @Positive(message = "Colaborador inválido.") Integer personId,
        @Size(max = 200, message = "Busca grande demais.") String q,
        Integer page) {

    /** the filter the service reads (an empty text is no filter) */
    public LogDTO.ChangeFilter filter() {
        return new LogDTO.ChangeFilter(from, to, blank(module), blank(action), blank(user), personId, blank(q));
    }

    public int pageOrFirst() {
        return page == null ? 1 : page;
    }

    static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

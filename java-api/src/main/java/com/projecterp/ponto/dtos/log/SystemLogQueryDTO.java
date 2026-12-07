package com.projecterp.ponto.dtos.log;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Query of the system operations log screen and of its CSV (the same filters, bound with @ModelAttribute).
 *
 * @param page page of 100 rows, from 1 (ignored by the CSV)
 */
public record SystemLogQueryDTO(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        @Size(max = 10, message = "Tipo inválido.") String type,
        @Size(max = 200, message = "Tabela inválida.") String table,
        @Size(max = 200, message = "Busca grande demais.") String observation,
        @Size(max = 120, message = "Login inválido.") String login,
        @Size(max = 64, message = "IP inválido.") String ip,
        @Size(max = 100, message = "Usuário inválido.") String user,
        @Positive(message = "Id inválido.") Integer id,
        Integer page) {

    /** the filter the service reads (an empty text is no filter) */
    public LogDTO.SystemFilter filter() {
        return new LogDTO.SystemFilter(
                from,
                to,
                ChangeLogQueryDTO.blank(type),
                ChangeLogQueryDTO.blank(table),
                ChangeLogQueryDTO.blank(observation),
                ChangeLogQueryDTO.blank(login),
                ChangeLogQueryDTO.blank(ip),
                ChangeLogQueryDTO.blank(user),
                id);
    }

    public int pageOrFirst() {
        return page == null ? 1 : page;
    }
}

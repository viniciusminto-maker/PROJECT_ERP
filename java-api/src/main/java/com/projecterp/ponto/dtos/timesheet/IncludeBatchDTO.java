package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Punches on several days at once, with the reason (Portaria 671: a manual inclusion needs one). All or nothing.
 * Old fields: pk -> employeeId, justificativa -> justificationId, dias -> days ({ data -> date, horas -> hours }).
 */
public record IncludeBatchDTO(
        Integer employeeId, Integer justificationId, @Valid @Size(max = 400, message = "Dias demais.") List<Day> days) {

    public record Day(LocalDate date, @Valid @Size(max = 50, message = "Horas demais.") List<PunchHourDTO> hours) {}
}

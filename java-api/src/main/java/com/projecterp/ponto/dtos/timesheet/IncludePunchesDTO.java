package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Punches to include on one day. Old fields: pk -> employeeId, data -> date, horas -> hours, justificativa -> justificationId. */
public record IncludePunchesDTO(
        Integer employeeId,
        LocalDate date,
        @Valid @Size(max = 50, message = "Horas demais.") List<PunchHourDTO> hours,
        Integer justificationId) {}

package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** On-call period on the dates. Old fields: pk -> employeeId, datas -> dates, inicio -> start, fim -> end ("HH:MM"). */
public record StandbyCreateDTO(
        Integer employeeId,
        @Size(max = 400, message = "Dias demais.") List<LocalDate> dates,
        @Size(max = 10, message = "Hora inválida.") String start,
        @Size(max = 10, message = "Hora inválida.") String end) {}

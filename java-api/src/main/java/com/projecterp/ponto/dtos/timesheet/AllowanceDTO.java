package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Allowance (calculo_002) on the dates. Old fields: pk -> employeeId, datas -> dates, eventoOrigem -> sourceEventId,
 * eventoDestino -> targetEventId, justificativa -> justificationId, integral -> wholeDay, horas -> hours ("HH:MM").
 */
public record AllowanceDTO(
        Integer employeeId,
        @Size(max = 400, message = "Dias demais.") List<LocalDate> dates,
        Integer sourceEventId,
        Integer targetEventId,
        Integer justificationId,
        Boolean wholeDay,
        @Size(max = 10, message = "Horas inválidas.") String hours) {}

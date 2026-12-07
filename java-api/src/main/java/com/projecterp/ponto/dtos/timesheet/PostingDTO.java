package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Manual posting (calculo_011). Old fields: pk -> employeeId, datas -> dates, evento -> eventId, horas -> hours ("HHH:MM"). */
public record PostingDTO(
        Integer employeeId,
        @Size(max = 400, message = "Dias demais.") List<LocalDate> dates,
        Integer eventId,
        @Size(max = 10, message = "Horas inválidas.") String hours) {}

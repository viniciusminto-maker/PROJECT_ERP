package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * create/update of a schedule: the same fields of ScheduleDTO (GET) without the id, which comes from the route (an id
 * sent in the body is ignored, as before). type: workday | compensatesLateness | british. Times are "HH:MM". days: the
 * 7 days, Sunday first (their index and name are ignored).
 */
public record ScheduleSaveDTO(
        Integer code,
        @Size(max = 500, message = "Nome do horário grande demais.") String description,
        String type,
        String weeklyHours,
        String breakATime,
        String breakBTime,
        Boolean singleFlexible,
        String art71Time,
        @Valid @Size(max = 7, message = "Configuração dos dias incompleta.") List<ScheduleDayDTO> days) {}

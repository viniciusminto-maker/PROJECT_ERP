package com.projecterp.ponto.dtos.classhours;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * classes to launch for a teacher: loose dates (calendar) OR a period (from/until) + ISO week days (1 = Monday ... 7 =
 * Sunday); the class hours; replace = clear the day first; makeTeacher = turn the employee into a teacher (linking from
 * the class hour screen, confirmed by the user)
 */
public record ClassLaunchDTO(
        @Size(max = 100, message = "Horas-aula demais.") List<Integer> classHourIds,
        @Size(max = 500, message = "Datas demais.") List<String> dates,
        @Size(max = 10, message = "Data inválida.") String from,
        @Size(max = 10, message = "Data inválida.") String until,
        @Size(max = 7, message = "Dias da semana demais.") List<Integer> weekDays,
        Boolean replace,
        Boolean makeTeacher) {}

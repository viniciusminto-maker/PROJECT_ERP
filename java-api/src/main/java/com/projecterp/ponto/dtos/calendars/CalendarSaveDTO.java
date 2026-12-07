package com.projecterp.ponto.dtos.calendars;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * create/update of a calendar: name, the WHOLE list of holidays (replaces the current one) and, optionally, the city
 * whose holiday base receives the municipal yearly holidays
 */
public record CalendarSaveDTO(
        @Size(max = 200, message = "Nome do calendário grande demais.") String description,
        @Valid @Size(max = 1000, message = "Feriados demais num calendário só.") List<HolidayInputDTO> holidays,
        @Positive(message = "Cidade inválida.") Integer cityId) {

    public List<HolidayInputDTO> holidaysOrEmpty() {
        return holidays == null ? List.of() : holidays;
    }
}

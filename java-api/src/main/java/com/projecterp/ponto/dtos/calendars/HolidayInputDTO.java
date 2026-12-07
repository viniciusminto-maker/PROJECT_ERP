package com.projecterp.ponto.dtos.calendars;

import jakarta.validation.constraints.Size;

/**
 * a holiday sent by the screen; the format and the business rules (valid date, description, movable holiday not
 * yearly) are checked by the service, with the line number in the message
 *
 * @param date "yyyy-mm-dd"
 * @param municipal also keep it in the city's holiday base (yearly ones only)
 */
public record HolidayInputDTO(
        @Size(max = 10, message = "Data inválida.") String date,
        @Size(max = 100, message = "Descrição do feriado grande demais.") String description,
        Boolean repeatsYearly,
        Boolean municipal) {}

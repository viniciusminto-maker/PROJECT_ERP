package com.projecterp.ponto.dtos.calendars;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * a holiday suggested for a new calendar
 *
 * @param source where it came from, as the screen shows it ("Nacional", "Estadual (SP)", "Municipal (MONTE ALTO)"...)
 * @param optional only for the API suggestions: optional day (Carnival, Corpus Christi); absent otherwise
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record HolidaySuggestionDTO(
        String date, boolean repeatsYearly, String description, String source, Boolean optional) {}

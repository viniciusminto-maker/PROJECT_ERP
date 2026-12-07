package com.projecterp.ponto.dtos.calendars;

/**
 * result of a create/update
 *
 * @param message text for the user (PT-BR)
 * @param municipalHolidaysSaved municipal holidays added to the city's base
 */
public record CalendarSaveResultDTO(Integer id, Integer code, String message, int municipalHolidaysSaved) {}

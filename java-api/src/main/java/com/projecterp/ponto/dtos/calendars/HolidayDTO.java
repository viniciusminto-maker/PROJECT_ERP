package com.projecterp.ponto.dtos.calendars;

/**
 * a holiday of a calendar (hs_tb_01131)
 *
 * @param date "yyyy-mm-dd"; a yearly holiday is stored in the year 2000 ("2000-12-25")
 * @param type stored type code (F = holiday)
 * @param movable the date changes every year (Easter-based): it cannot repeat yearly
 */
public record HolidayDTO(String date, boolean repeatsYearly, String type, String description, boolean movable) {}

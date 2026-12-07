package com.projecterp.ponto.dtos.calendars;

import java.util.List;

/** a calendar and its holidays (yearly ones first) */
public record CalendarDetailDTO(CalendarDTO calendar, List<HolidayDTO> holidays) {}

package com.projecterp.ponto.dtos.calendars;

import com.projecterp.ponto.dtos.common.CityDTO;
import java.util.List;

/** suggestions for a city (null city = national only) for this year and the next two */
public record HolidaySuggestionsDTO(CityDTO city, List<Integer> years, List<HolidaySuggestionDTO> items) {}

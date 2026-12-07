package com.projecterp.ponto.dtos.nr1;

import java.util.Map;

/** the result of each reading, by its serial, and the notice about what the indicator is */
public record Nr1ReadingsResultDTO(Map<String, Nr1ReadingResultDTO> items, String warning) {}

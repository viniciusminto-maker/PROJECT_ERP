package com.projecterp.ponto.dtos.personsextra;

import java.util.List;

/** the situation types and the situations of a person (newest first) */
public record SituationsDTO(List<String> types, List<SituationDTO> items) {}

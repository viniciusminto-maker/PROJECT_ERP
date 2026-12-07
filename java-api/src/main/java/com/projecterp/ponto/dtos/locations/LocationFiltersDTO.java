package com.projecterp.ponto.dtos.locations;

import java.util.List;

/** the filters of the locations report: the caller's companies and the departments */
public record LocationFiltersDTO(List<NamedItemDTO> companies, List<NamedItemDTO> departments) {}

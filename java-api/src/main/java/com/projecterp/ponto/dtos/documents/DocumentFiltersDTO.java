package com.projecterp.ponto.dtos.documents;

import java.util.List;

/** the filter options: only the companies, departments and job titles that appear in the documents */
public record DocumentFiltersDTO(
        List<FilterOptionDTO> companies, List<FilterOptionDTO> departments, List<FilterOptionDTO> jobTitles) {}

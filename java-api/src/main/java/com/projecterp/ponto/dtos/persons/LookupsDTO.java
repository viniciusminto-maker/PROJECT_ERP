package com.projecterp.ponto.dtos.persons;

import java.util.List;

/** the lists of the person registration form (companies limited to the caller's companies) */
public record LookupsDTO(
        List<LookupItemDTO> companies,
        List<LookupItemDTO> departments,
        List<LookupItemDTO> costCenters,
        List<LookupItemDTO> jobTitles,
        List<LookupItemDTO> schedules,
        List<LookupItemDTO> parameters,
        List<LookupItemDTO> calendars,
        List<LookupItemDTO> lateTolerances,
        List<LookupItemDTO> overtimeTolerances,
        List<LookupItemDTO> locations) {}

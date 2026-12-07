package com.projecterp.ponto.dtos.personsextra;

/** vacation, leave or dismissal of a person; dates "yyyy-mm-dd" (start null for a dismissal); days counts both ends */
public record SituationDTO(
        Integer id,
        String type,
        String start,
        String end,
        Integer justificationId,
        String justification,
        String notes,
        Long days) {}

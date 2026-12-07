package com.projecterp.ponto.dtos.persons;

import com.fasterxml.jackson.annotation.JsonInclude;

/** a justification created (or the one that already existed with the same description) */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record JustificationSavedDTO(
        Integer id, Integer code, String description, boolean alreadyExisted, String message) {}

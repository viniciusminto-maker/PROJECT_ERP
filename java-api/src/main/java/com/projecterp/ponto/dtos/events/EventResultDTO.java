package com.projecterp.ponto.dtos.events;

import com.fasterxml.jackson.annotation.JsonInclude;

/** answer of a write: the id (absent on delete) and the message the screen shows */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventResultDTO(Integer id, String message) {}

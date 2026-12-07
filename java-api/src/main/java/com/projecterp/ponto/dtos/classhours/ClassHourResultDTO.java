package com.projecterp.ponto.dtos.classhours;

import com.fasterxml.jackson.annotation.JsonInclude;

/** answer of a write: the class hour id (absent on delete) and the message the screen shows */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ClassHourResultDTO(Integer id, String message) {}

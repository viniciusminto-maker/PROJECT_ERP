package com.projecterp.ponto.dtos.peoplemanager;

import jakarta.validation.constraints.NotNull;

/** marks (true) or unmarks (false) the employee as people manager */
public record PeopleManagerUpdateDTO(@NotNull(message = "obrigatório") Boolean manager) {}

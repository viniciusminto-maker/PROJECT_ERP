package com.projecterp.ponto.dtos.peoplemanager;

import com.fasterxml.jackson.annotation.JsonInclude;

/** whether the employee is a people manager (and, after a change, the text for the user) */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PeopleManagerDTO(boolean manager, String message) {}

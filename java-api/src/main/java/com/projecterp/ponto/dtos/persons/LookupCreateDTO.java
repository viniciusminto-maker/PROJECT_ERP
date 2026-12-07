package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.Size;

/** a new item of a registration list: code and description (stored with up to 200 characters) */
public record LookupCreateDTO(
        Integer code, @Size(max = 1000, message = "Descrição grande demais.") String description) {}

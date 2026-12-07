package com.projecterp.ponto.dtos.persons;

import jakarta.validation.constraints.Size;

/** the CPF typed in the app */
public record CpfQueryDTO(@Size(max = 40, message = "CPF inválido.") String cpf) {}

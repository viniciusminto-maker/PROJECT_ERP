package com.projecterp.ponto.dtos.peoplemanager;

import jakarta.validation.constraints.Size;

/** a grant (HR or people manager) and, when the operation is about one employee, that employee */
public record GrantRequestDTO(@Size(max = 200, message = "Autorização inválida.") String grant, Long employeeId) {}

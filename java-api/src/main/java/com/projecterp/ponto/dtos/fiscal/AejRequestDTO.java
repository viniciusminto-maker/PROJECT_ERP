package com.projecterp.ponto.dtos.fiscal;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** POST /api/fiscal/aej (old ini, fim, empresa, pessoas). */
public record AejRequestDTO(
        LocalDate start,
        LocalDate end,
        Integer companyId,
        @Size(max = 20000, message = "Colaboradores demais.") List<Integer> employeeIds) {}

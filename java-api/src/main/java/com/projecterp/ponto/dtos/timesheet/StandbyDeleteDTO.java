package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.util.List;

/** On-call periods to delete for the employee. Old fields: pk -> employeeId, ids. */
public record StandbyDeleteDTO(Integer employeeId, @Size(max = 1000, message = "Itens demais.") List<Integer> ids) {}

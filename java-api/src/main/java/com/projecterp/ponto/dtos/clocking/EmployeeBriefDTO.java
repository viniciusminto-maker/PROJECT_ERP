package com.projecterp.ponto.dtos.clocking;

/** An active employee of the closure list (old pk, nome, cracha, folha). */
public record EmployeeBriefDTO(Integer employeeId, String name, Long badge, String payrollCode) {}

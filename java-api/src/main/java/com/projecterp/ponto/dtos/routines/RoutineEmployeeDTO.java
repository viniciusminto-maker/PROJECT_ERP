package com.projecterp.ponto.dtos.routines;

import java.time.LocalDate;

/** An active employee of the routines (old pk, nome, cracha, empresa, aberto). openPeriodStart: start of the company's open period. */
public record RoutineEmployeeDTO(Integer id, String name, Long badge, Integer companyId, LocalDate openPeriodStart) {}

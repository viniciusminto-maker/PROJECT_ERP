package com.projecterp.ponto.dtos.timesheet;

import java.time.LocalDate;

/*
 * An inconsistency of the collective timesheet. type: missing_punch (old fm), absence (falta), late (atraso),
 * early_leave (saida). Old fields: pk -> employeeId, data -> date, tipo -> type, detalhe -> detail, atividade ->
 * activity, evento -> eventId, minutos -> minutes, nome -> name, cracha -> badge, departamento -> department, empresa ->
 * companyId.
 */
public record CollectiveIssueDTO(
        Integer employeeId,
        LocalDate date,
        String type,
        String detail,
        Integer activity,
        Integer eventId,
        Long minutes,
        String name,
        Long badge,
        String department,
        Integer companyId) {}

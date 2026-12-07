package com.projecterp.ponto.dtos.timesheet;

import java.time.LocalDate;

/*
 * Filter of the collective timesheet. Old fields: ini -> start, fim -> end, empresa -> companyId, departamento ->
 * departmentId, cargo -> roleId, minimoAtraso -> minimumLateMinutes, tipos -> types { fm -> missingPunch, falta ->
 * absence, atraso -> late, saida -> earlyLeave } (each one on unless false).
 */
public record CollectivePendingDTO(
        LocalDate start,
        LocalDate end,
        Integer companyId,
        Integer departmentId,
        Integer roleId,
        Integer minimumLateMinutes,
        Types types) {

    public record Types(Boolean missingPunch, Boolean absence, Boolean late, Boolean earlyLeave) {}
}

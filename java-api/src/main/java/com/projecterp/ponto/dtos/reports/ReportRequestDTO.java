package com.projecterp.ponto.dtos.reports;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Body of the reports (POST /api/reports/*). Old fields: ini (start), fim (end), referencia (referenceDate), empresa
 * (companyId), departamento (departmentId), cargo (jobTitleId), pessoas (employeeIds), desligados (includeDismissed),
 * somenteResumo (summaryOnly, default true), somenteFolha (payrollOnly), tipos (types), minimoHoraExtra
 * (minimumOvertime), minimoAtraso (minimumLateness), eventos (eventIds), mostrarZerados (showZeros).
 * Each report reads only its fields.
 */
public record ReportRequestDTO(
        LocalDate start,
        LocalDate end,
        LocalDate referenceDate,
        Integer companyId,
        Integer departmentId,
        Integer jobTitleId,
        @Size(max = 20000, message = "Colaboradores demais.") List<Integer> employeeIds,
        Boolean includeDismissed,
        Boolean summaryOnly,
        Boolean payrollOnly,
        @Valid OccurrenceTypes types,
        Integer minimumOvertime,
        Integer minimumLateness,
        List<Integer> eventIds,
        Boolean showZeros) {

    /*
     * Occurrence types (old tipos). Default on when absent: missingPunch (fm), absence (falta), overtime (horaExtra),
     * lateness (atraso), noWorkday (semJornada), scheduleDivergence (divergencia). Default off: onLeave (afastado),
     * vacation (ferias), dismissed (desligado), dayOff (folga), rest (descanso), holiday (feriado).
     */
    public record OccurrenceTypes(
            Boolean missingPunch,
            Boolean absence,
            Boolean overtime,
            Boolean lateness,
            Boolean noWorkday,
            Boolean scheduleDivergence,
            Boolean onLeave,
            Boolean vacation,
            Boolean dismissed,
            Boolean dayOff,
            Boolean rest,
            Boolean holiday) {}
}

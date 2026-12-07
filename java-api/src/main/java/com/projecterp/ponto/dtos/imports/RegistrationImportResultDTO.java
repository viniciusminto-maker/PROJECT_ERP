package com.projecterp.ponto.dtos.imports;

import java.util.List;

/**
 * Result of the registration import. Old fields: simulado -> simulated, empresas -> companies, departamentos ->
 * departments, centros -> costCenters, cargos -> jobs, horarios -> schedules ({novas|novos, existentes} -> {created,
 * existing}), funcionarios -> employees ({importados, pulados, motivos} -> {imported, skipped, reasons}).
 */
public record RegistrationImportResultDTO(
        boolean simulated,
        Count companies,
        Count departments,
        Count costCenters,
        Count jobs,
        Count schedules,
        Employees employees) {

    public record Count(int created, int existing) {}

    /** reasons: at most 50, "NAME (crachá N): reason" */
    public record Employees(int imported, int skipped, List<String> reasons) {}
}

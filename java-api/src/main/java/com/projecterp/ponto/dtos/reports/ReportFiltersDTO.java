package com.projecterp.ponto.dtos.reports;

import java.time.LocalDate;
import java.util.List;

/*
 * Filters of the report screens (also used by the dashboard, fiscal and collective screens). Old: { ok, empresas,
 * departamentos, cargos, pessoas }.
 */
public record ReportFiltersDTO(
        List<Company> companies, List<Department> departments, List<JobTitle> jobTitles, List<Employee> employees) {

    /** old empresas[]: id, codigo, descricao, ini, fim (open period) */
    public record Company(Integer id, Integer code, String description, LocalDate start, LocalDate end) {}

    /** old departamentos[]: id, codigo, descricao */
    public record Department(Integer id, String code, String description) {}

    /** old cargos[]: id, codigo, descricao */
    public record JobTitle(Integer id, Integer code, String description) {}

    /** old pessoas[]: pk, nome, cracha, empresa, departamento, cargo, desligado */
    public record Employee(
            Integer id,
            String name,
            Long badge,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            boolean dismissed) {}
}

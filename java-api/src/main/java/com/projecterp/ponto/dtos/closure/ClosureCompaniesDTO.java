package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.time.LocalDate;
import java.util.List;

/*
 * Closure situation of the companies (old { ok, motor, hoje, items }).
 *
 * @param engineAvailable the calculation routine exists in the base (old motor)
 */
public record ClosureCompaniesDTO(boolean engineAvailable, LocalDate today, List<Company> items) {

    /*
     * Old items[]: id, codigo, nome, ini, fim, pessoas, vencido, proximo, anterior, natural, reaberto, job.
     *
     * @param expired the open period ended before today (old vencido)
     */
    public record Company(
            Integer id,
            Integer code,
            String name,
            LocalDate start,
            LocalDate end,
            long activeEmployees,
            boolean expired,
            PeriodDTO next,
            PeriodDTO previous,
            PeriodDTO natural,
            boolean reopened,
            ClosureJobDTO job) {}
}

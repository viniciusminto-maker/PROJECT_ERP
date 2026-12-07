package com.projecterp.ponto.dtos.routines;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Routines -> recalculation: the request and the answer. */
public final class RecalculationDTO {
    private RecalculationDTO() {}

    /*
     * Old body: ini, fim, datas, pessoas, empresa, calendario. dates (loose days, invalid ones ignored) wins over the
     * start/end period. employeeIds: more than 5000 are cut to the first 5000, as before.
     */
    public record Request(
            LocalDate start,
            LocalDate end,
            @Size(max = 10000, message = "Datas demais.") List<String> dates,
            List<Integer> employeeIds,
            @Positive(message = "Empresa inválida.") Integer companyId,
            @Positive(message = "Calendário inválido.") Integer calendarId) {}

    /** old answer: { ok, job, faixas, pessoas, fechados } */
    public record Result(JobDTO job, List<PeriodDTO> bands, int employees, int closedEmployees) {}
}

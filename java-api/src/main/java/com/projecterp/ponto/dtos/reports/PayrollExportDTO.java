package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Routines -> payroll export (POST /api/routines/payroll). */
public final class PayrollExportDTO {
    private PayrollExportDTO() {}

    /*
     * Old body: referencia (referenceDate), empresa, departamento, cargo, pessoas, desligados, formato (previa|csv|txt ->
     * format preview|csv|txt), horas (decimal|hhmm -> hours), id (folha|cracha -> idField payrollCode|badge),
     * codificacao (ansi|utf8 -> encoding), cabecalho (header, default true).
     */
    public record Request(
            LocalDate referenceDate,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            List<Integer> employeeIds,
            Boolean includeDismissed,
            @Pattern(regexp = "preview|csv|txt", message = "Formato inválido.") String format,
            @Pattern(regexp = "decimal|hhmm", message = "Horas inválidas.") String hours,
            @Pattern(regexp = "payrollCode|badge", message = "Identificação inválida.") String idField,
            @Pattern(regexp = "ansi|utf8", message = "Codificação inválida.") String encoding,
            Boolean header) {}

    /*
     * A line (old linhas[]: folha, cracha, nome, empresa, codigo, descricao, tipo (H|D|V), valor, quantidade (text as in
     * the CSV)).
     */
    public record Line(
            String payrollCode,
            String badge,
            String name,
            String company,
            Integer code,
            String description,
            String type,
            BigDecimal value,
            String quantity) {}

    /** an employee without the chosen identification (old semIdentificacao[]: cracha, nome) */
    public record WithoutId(String badge, String name) {}

    /*
     * Preview (old { ok, periodo, linhas, semIdentificacao, eventosFolha, pessoas }); period: { start, end } of the
     * closure period, empty when unknown.
     */
    public record Preview(
            PeriodDTO period, List<Line> lines, List<WithoutId> withoutId, int payrollEvents, int employees) {}

    /** a file to download */
    public record File(String name, String contentType, byte[] content) {}
}

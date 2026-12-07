package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Time card report: old { ok, periodo, espelhos }. */
public record TimeCardReportDTO(PeriodDTO period, List<TimeCard> timeCards) {

    /*
     * One employee (old espelhos[]: cabecalho, colunas, totais, outrosTotais, dias, resumo, justificativas, bh). The
     * columns, totals and days are the timesheet grid (docs/contrato/timesheet.md).
     */
    public record TimeCard(
            Header header,
            List<String> columns,
            List<String> totals,
            List<GridDTO.OtherTotal> otherTotals,
            List<GridDTO.Day> days,
            List<SummaryLine> summary,
            List<Justification> justifications,
            HourBank hourBank) {}

    /*
     * Old cabecalho: empresa, cnpj, tipoDoc (CNPJ|CPF), cei, endereco, horario, categoria, nome, cracha, folha, admissao,
     * departamento, cargo, pis, cpf, ctps.
     */
    public record Header(
            String company,
            String cnpj,
            String documentType,
            String cei,
            String address,
            String schedule,
            String category,
            String name,
            Long badge,
            String payrollCode,
            LocalDate admissionDate,
            String department,
            String jobTitle,
            String pis,
            String cpf,
            String ctps) {}

    /** old resumo[]: codigo, descricao, tipo, valor */
    public record SummaryLine(String code, String description, String type, BigDecimal value) {}

    /** old justificativas[]: data, codigo, descricao */
    public record Justification(LocalDate date, String code, String description) {}

    /** old bh: anterior, credito, debito, saldo (null when all zero) */
    public record HourBank(BigDecimal previous, BigDecimal credit, BigDecimal debit, BigDecimal balance) {}
}

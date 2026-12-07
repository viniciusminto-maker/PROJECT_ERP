package com.projecterp.ponto.dtos.reports;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.util.List;

/** Hour bank report: old { ok, periodo, linhas }. */
public record HourBankReportDTO(PeriodDTO period, List<Row> rows) {

    /*
     * Old linhas[]: empresa, cracha, nome, departamento, cargo, saldoAnterior, credito, debito, saldoAtual (texts "HH:MM"
     * as the function writes them), pk.
     */
    public record Row(
            String company,
            String badge,
            String name,
            String department,
            String jobTitle,
            String previousBalance,
            String credit,
            String debit,
            String currentBalance,
            Integer employeeId) {}
}

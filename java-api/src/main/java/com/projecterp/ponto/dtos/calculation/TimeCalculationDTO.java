package com.projecterp.ponto.dtos.calculation;

import com.projecterp.ponto.dtos.timesheet.GridDTO;
import java.time.LocalDate;
import java.util.List;

/*
 * The app's time calculation of one employee (old apuracaoApp: the grid fields at the top level, without atividades,
 * plus situacoes, bh, origemPeriodo, indice, periodos, periodosHistorico). The grid now comes nested in "grid".
 *
 * @param periodSource "open" (old aberto) or "history" (old historico) of the period shown
 * @param index position of the period shown in "periods" (0 = the open one)
 * @param historyPeriodCount how many closed periods come after the open one (old periodosHistorico)
 * @param hourBank balances of the period counted from the admission; null when the base cannot answer (old bh)
 */
public record TimeCalculationDTO(
        GridDTO grid,
        List<Situation> situations,
        HourBank hourBank,
        String periodSource,
        int index,
        List<AppPeriod> periods,
        int historyPeriodCount) {

    /** a period the app navigates (old periodos[]: ini, fim, origem aberto|historico -> start, end, source) */
    public record AppPeriod(LocalDate start, LocalDate end, String source) {}

    /** vacation, leave, certificate... in the period (old situacoes[]: tipo, inicio, fim, motivo, obs) */
    public record Situation(String type, LocalDate start, LocalDate end, String reason, String note) {}

    /** hour bank in minutes (old bh: anterior, credito, debito, saldo) */
    public record HourBank(double previous, double credit, double debit, double balance) {}
}

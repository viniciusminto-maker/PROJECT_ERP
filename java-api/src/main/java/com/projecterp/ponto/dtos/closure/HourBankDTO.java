package com.projecterp.ponto.dtos.closure;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.util.List;

/*
 * Hour bank balances of a company in a period (old { ok, periodo, itens, eventos, sugestao, semParametro, totais }).
 *
 * @param withoutParameter names of the employees whose parameter has no surplus event for the balance sign (old
 *     semParametro)
 */
public record HourBankDTO(
        PeriodDTO period,
        List<Item> items,
        List<EventOption> events,
        Suggestion suggestion,
        List<String> withoutParameter,
        Totals totals) {

    /** old itens[]: pk, nome, departamento, saldo ("HH:MM", may be negative), minutos */
    public record Item(Integer employeeId, String name, String department, String balance, long minutes) {}

    /** old eventos[]: id, codigo, descricao */
    public record EventOption(Integer id, Integer code, String description) {}

    /** most frequent surplus events of the parameters (old sugestao: pagamento, desconto) */
    public record Suggestion(Integer payment, Integer discount) {}

    /** old totais: positivos, negativos */
    public record Totals(int positive, int negative) {}
}

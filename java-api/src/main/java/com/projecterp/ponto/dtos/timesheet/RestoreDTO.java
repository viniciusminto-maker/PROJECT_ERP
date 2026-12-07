package com.projecterp.ponto.dtos.timesheet;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/*
 * Restores the days (calculo_001 cleaning) and recalculates. Old fields: pk -> employeeId, datas -> dates, opcoes ->
 * options { batidas -> punches, horario -> schedule, atividade -> activity, virada -> rollover, parametro -> parameter,
 * abonos -> allowances (true = the allowances are recalculated too) }.
 */
public record RestoreDTO(
        Integer employeeId, @Size(max = 400, message = "Dias demais.") List<LocalDate> dates, Options options) {

    public record Options(
            boolean punches,
            boolean schedule,
            boolean activity,
            boolean rollover,
            boolean parameter,
            boolean allowances) {}
}

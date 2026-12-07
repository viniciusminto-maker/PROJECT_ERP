package com.projecterp.ponto.dtos.timesheet;

import com.projecterp.ponto.enums.DayStatus;
import com.projecterp.ponto.enums.EventSource;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/*
 * The timesheet grid of one employee in a period (old montarGrade), used by the timesheet screen, the time card,
 * reports, the closure documents and the app's time calculation. Contract old -> new: docs/contrato/timesheet.md.
 *
 * @param columns titles of the event columns configured in the employee's parameter (old colunas)
 * @param totals "HH:MM" per column in the period, null when zero (old totais)
 * @param otherTotals events outside the columns, by description (old outrosTotais)
 * @param activities activity code -> label (old atividades)
 */
public record GridDTO(
        PeriodDTO period,
        boolean engineAvailable,
        boolean alreadyClosed,
        Employee employee,
        List<String> columns,
        List<String> totals,
        List<OtherTotal> otherTotals,
        Map<String, String> activities,
        List<Day> days) {

    /** old colaborador: pk, nome, cracha, folha, empresa, empresaId, desligado, periodoEmpresa, admissao */
    public record Employee(
            Integer id,
            String name,
            Long badge,
            String payrollCode,
            String company,
            Integer companyId,
            boolean dismissed,
            PeriodDTO companyPeriod,
            LocalDate admissionDate) {}

    /** old outrosTotais[]: descricao, total */
    public record OtherTotal(String description, String total) {}

    /*
     * One day. Old fields: data, diaSemana, dsm, status, jornada, horario, atividade, atividadeNome, parametro,
     * parametroId, marcas, eventos, outros, eventosDia, abono.
     */
    public record Day(
            LocalDate date,
            String weekday,
            int weekdayIndex,
            DayStatus status,
            String workday,
            Integer schedule,
            Integer activity,
            String activityName,
            Integer parameter,
            Integer parameterId,
            List<Punch> punches,
            List<String> columnTotals,
            List<OtherEvent> others,
            List<DayEvent> dayEvents,
            Allowance allowance) {}

    /*
     * A punch mark. type: O original, I included (also the rollover types), F missing, D disregarded (only with
     * showDisregarded). dayOffset: -1/0/1 when the punch belongs to the previous/same/next day. clock: series of the
     * clock (original punches only). Old fields: id, hora, tipo, deslocamento, relogio, local, justificativa.
     */
    public record Punch(
            long id, String time, String type, int dayOffset, String clock, Location location, String justification) {}

    /** GPS of an app punch (old local: lat, lng, precisao) */
    public record Location(Double lat, Double lng, Long accuracy) {}

    /** an event outside the columns on the day (old outros[]: codigo, descricao, total) */
    public record OtherEvent(Integer code, String description, String total) {}

    /** an event of the day with a positive total (old eventosDia[]: id, codigo, descricao, minutos, total, origem) */
    public record DayEvent(
            Integer id, Integer code, String description, long minutes, String total, EventSource source) {}

    /** the allowance of the day (old abono: total, motivo) */
    public record Allowance(String total, String reason) {}
}

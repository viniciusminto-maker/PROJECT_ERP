package com.projecterp.ponto.dtos.routines;

import java.time.LocalDate;
import java.util.List;

/** Routines -> allowance schedules: list, one schedule, save and delete. */
public final class AllowanceScheduleDTO {
    private AllowanceScheduleDTO() {}

    /*
     * A schedule of the list (old items[]: id, codigo, descricao, tipo, valor, origem, destino, justificativa, datas,
     * primeira, ultima, pessoas).
     */
    public record Summary(
            Integer id,
            Integer code,
            String description,
            String type,
            Integer value,
            String origin,
            String destination,
            String justification,
            int dateCount,
            LocalDate firstDate,
            LocalDate lastDate,
            int employeeCount) {}

    /** old { ok, items, proximoCodigo } */
    public record ListResult(List<Summary> items, int nextCode) {}

    /*
     * One schedule (old programacao: id, codigo, descricao, atuacao, tipo, valor, minimo, maximo, origem, destino,
     * justificativa). acting: A/E/S; type: T (total) or P (partial, value = minutes to allow).
     */
    public record Schedule(
            Integer id,
            Integer code,
            String description,
            String acting,
            String type,
            Integer value,
            Integer minimum,
            Integer maximum,
            Integer originEventId,
            Integer destinationEventId,
            Integer justificationId) {}

    /** an employee of the schedule (old pessoas[]: pk, nome, cracha, empresa) */
    public record Employee(Integer id, String name, Long badge, Integer companyId) {}

    /** old { ok, programacao, datas, pessoas } */
    public record Detail(Schedule schedule, List<LocalDate> dates, List<Employee> employees) {}

    /*
     * Save (old body: id, codigo, descricao, atuacao, tipo, valor, minimo, maximo, origem, destino, justificativa, datas,
     * pessoas). id empty/0 = new. Invalid values answer 422 with the old messages ("Código inválido."...).
     */
    public record SaveRequest(
            Integer id,
            Integer code,
            String description,
            String acting,
            String type,
            Integer value,
            Integer minimum,
            Integer maximum,
            Integer originEventId,
            Integer destinationEventId,
            Integer justificationId,
            List<String> dates,
            List<Integer> employeeIds) {}

    /** what the schedule had before the change (old antes: datas, pessoas), for the change log */
    public record Previous(List<LocalDate> dates, List<Integer> employeeIds) {}

    /** old { ok, id?, mensagem, antes } */
    public record SaveResult(Integer id, String message, Previous previous) {}
}

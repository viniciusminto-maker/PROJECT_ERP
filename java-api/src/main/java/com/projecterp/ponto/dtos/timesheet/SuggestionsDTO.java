package com.projecterp.ponto.dtos.timesheet;

import java.time.LocalDate;
import java.util.List;

/*
 * Smart punch suggestions of a period. Old fields: periodo -> period, sugestoes -> suggestions, costume -> habit,
 * simulado -> simulated.
 */
public record SuggestionsDTO(PeriodDTO period, List<DaySuggestion> suggestions, Habit habit, boolean simulated) {

    /*
     * One day. Old fields: data -> date, diaSemana -> weekday, jornada -> workday, existentes -> existing (times),
     * incluir -> include, desconsiderar -> disregard, resultado -> result.
     */
    public record DaySuggestion(
            LocalDate date,
            String weekday,
            String workday,
            List<String> existing,
            List<SuggestedPunch> include,
            List<Disregard> disregard,
            Result result) {}

    /** a punch to include. Old fields: hora -> time, deslocamento -> dayOffset, motivo -> reason */
    public record SuggestedPunch(String time, int dayOffset, String reason) {}

    /** a repeated clock punch to disregard. Old fields: id, hora -> time, motivo -> reason */
    public record Disregard(long id, String time, String reason) {}

    /** what the simulation says. Old fields: ok, texto -> text */
    public record Result(boolean ok, String text) {}

    /** the employee's usual lunch exit (median minutes) over the days. Old fields: saida -> mealExit, dias -> days */
    public record Habit(Integer mealExit, int days) {}
}

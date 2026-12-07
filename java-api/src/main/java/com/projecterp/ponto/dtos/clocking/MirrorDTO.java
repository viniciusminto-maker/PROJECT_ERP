package com.projecterp.ponto.dtos.clocking;

import com.projecterp.ponto.dtos.timesheet.PeriodDTO;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/*
 * The simple time mirror of the app and the web clock (GET /api/clocking/days, /day and /period). Minutes of the day
 * (0..1440). Contract old -> new: docs/contrato/clocking.md.
 */
public final class MirrorDTO {
    private MirrorDTO() {}

    /** planned times of the weekday in the schedule (old previsto: e1, s1, e2, s2) */
    public record Planned(Double entry1, Double exit1, Double entry2, Double exit2) {
        public static final Planned EMPTY = new Planned(null, null, null, null);
    }

    /*
     * A slot of the day: entry1/exit1/entry2/exit2 with the punch closest to the planned time.
     * Old fields: key (e1/s1/e2/s2), previsto, hora, dtMarc, id, atraso.
     */
    public record Slot(String key, Double planned, Double minute, LocalDateTime punchTime, Long id, Double delay) {}

    /** hours of a day or period (old trabalhadoMin, abonoMin, totalMin, baseMin, saldoMin) */
    public record Hours(
            double workedMinutes,
            double allowanceMinutes,
            double totalMinutes,
            Double baseMinutes,
            double balanceMinutes) {}

    /*
     * One day of the list (old data, dsm, qtdMarc, temAbono, virada, previsto, slots + the hours).
     */
    public record DaySummary(
            LocalDate date,
            int weekdayIndex,
            long punchCount,
            boolean hasAllowance,
            boolean rollover,
            Planned planned,
            List<Slot> slots,
            Hours hours) {}

    /** a punch row of the day (old id, dtMarc, atividade, tipo, justificativa, excluida, virada) */
    public record DayPunch(
            long id,
            LocalDateTime punchTime,
            Integer activity,
            String type,
            Integer justificationId,
            Boolean deleted,
            int rollover) {}

    /** an allowance of the day (old id = creation time, justificativa, dtMarc, totalMin, justificativaNome) */
    public record DayAllowance(
            LocalDateTime id,
            Integer justificationId,
            LocalDateTime date,
            Integer totalMinutes,
            String justificationName) {}

    /** GET /api/clocking/day (old ok, data, marks, abonos, totais, virada, previsto, slots) */
    public record DayDetail(
            LocalDate date,
            List<DayPunch> punches,
            List<DayAllowance> allowances,
            Hours totals,
            boolean rollover,
            Planned planned,
            List<Slot> slots) {}

    /** GET /api/clocking/period (old ok, periodo{ini,fim}, dias, totais) */
    public record Period(PeriodDTO period, List<DaySummary> days, Hours totals) {}
}

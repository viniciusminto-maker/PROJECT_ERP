package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;

import com.projecterp.ponto.dtos.personsextra.RosterDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDayDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDayInputDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSaveDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSummaryDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Key;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Rosters. The sequence is the cycle: T and the schedule code for a worked day (T101), F for a day off and D for rest,
 * separated by space or comma.
 */
public final class RostersSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "1");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "12X36");
    private static final Column START =
            required("Início do ciclo", "start", "dd/mm/aaaa (primeiro dia da sequência)", "01/01/2026");
    private static final Column SEQUENCE =
            required("Sequência", "sequence", "ex.: T101 F (12x36) ou T101 T101 T101 T101 T101 F D", "T101 F");
    private static final Column BASE_HOURS = optional("Horas base", "baseHours", "número", "");

    private static final Key<List<RosterSummaryDTO>> ROSTERS = Key.of("rosters");

    private final SheetServices s;

    public RostersSheet(SheetServices s) {
        super(
                "rosters",
                "Escalas",
                "Cadastros",
                "Chave: Código. A sequência é o ciclo da escala: T e o código do horário para dia trabalhado (ex.: T101), F para folga e D para descanso, separados por espaço ou vírgula.",
                List.of(CODE, DESCRIPTION, START, SEQUENCE, BASE_HOURS));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_REGISTRATIONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_REGISTRATIONS_WRITE;
    }

    private List<RosterSummaryDTO> all(Context x) {
        return x.memo(ROSTERS, () -> s.rosters().list());
    }

    private static List<RosterDayDTO> days(RosterDTO e) {
        List<RosterDayDTO> days = get(e, RosterDTO::days);
        return days == null ? List.of() : days;
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (RosterSummaryDTO m : all(x)) {
            RosterDTO e = s.rosters().getById(m.id());
            List<String> sequence = new ArrayList<>();
            for (RosterDayDTO d : days(e))
                sequence.add("T".equals(d.type()) ? "T" + code(d.scheduleCode()) : String.valueOf(d.type()));
            out.add(new Line()
                    .set(CODE, code(e.code()))
                    .set(DESCRIPTION, e.description())
                    .set(START, SheetValues.brDate(e.start()))
                    .set(SEQUENCE, String.join(" ", sequence))
                    .set(BASE_HOURS, code(e.baseHours())));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), RosterSummaryDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        RosterSummaryDTO listed = SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE)));
        RosterDTO c = listed == null ? null : s.rosters().getById(listed.id());
        Double code = SheetValues.number(r.text(CODE), "Código");
        String start;
        if (r.has(START)) start = SheetValues.isoDate(r.text(START), "Início do ciclo");
        else if (listed == null) throw new SheetException("Preencha \"Início do ciclo\".");
        else start = get(c, RosterDTO::start);
        Double baseHours = r.has(BASE_HOURS) ? SheetValues.number(r.text(BASE_HOURS), "Horas base") : null;
        List<RosterDayInputDTO> days;
        if (r.has(SEQUENCE)) days = sequence(x, r.text(SEQUENCE));
        else if (listed == null) throw new SheetException("Preencha \"Sequência\".");
        else days = keptDays(days(c));
        RosterSaveDTO body = s.bridge()
                .valid(new RosterSaveDTO(
                        SheetValues.integer(code),
                        r.text(DESCRIPTION),
                        start,
                        r.has(BASE_HOURS) ? SheetValues.integer(baseHours) : get(c, RosterDTO::baseHours),
                        get(c, RosterDTO::dsr),
                        get(c, RosterDTO::restDayOff),
                        get(c, RosterDTO::nightShiftBonus),
                        get(c, RosterDTO::holidayAsNormalDay),
                        get(c, RosterDTO::sundayAsNormalDay),
                        get(c, RosterDTO::absenceOnHoliday),
                        get(c, RosterDTO::vacationAsNormalDay),
                        get(c, RosterDTO::compensatedBridge),
                        days));
        if (listed == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.ROSTERS, body, () -> s.rosters()
                    .create(body, x.who()));
            x.forget(ROSTERS);
            return Saved.CREATED;
        }
        int id = listed.id();
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.ROSTERS, id), body, () -> s.rosters()
                .update(id, body, x.who()));
        return Saved.UPDATED;
    }

    /** "T101 F D" -> the days of the cycle */
    private List<RosterDayInputDTO> sequence(Context x, String text) {
        List<RosterDayInputDTO> days = new ArrayList<>();
        for (String token : text.toUpperCase(Locale.ROOT).split("[\\s,;]+")) {
            if (token.isEmpty()) continue;
            if (token.equals("F") || token.equals("D")) {
                days.add(new RosterDayInputDTO(token, null));
                continue;
            }
            String scheduleCode = token.replaceFirst("^T[:\\-]?", "");
            if (!scheduleCode.matches("\\d+"))
                throw new SheetException("Sequência: \"" + token + "\" não é T + código do horário, F ou D.");
            days.add(new RosterDayInputDTO(
                    "T",
                    SheetValues.idByCode(
                            SheetLists.schedules(s, x),
                            ScheduleSummaryDTO::code,
                            ScheduleSummaryDTO::id,
                            scheduleCode,
                            "Horário")));
        }
        return days;
    }

    /** the current sequence kept as it is (the detail has scheduleId) */
    private static List<RosterDayInputDTO> keptDays(List<RosterDayDTO> current) {
        List<RosterDayInputDTO> days = new ArrayList<>();
        for (RosterDayDTO d : current) days.add(new RosterDayInputDTO(d.type(), d.scheduleId()));
        return days;
    }
}

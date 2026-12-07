package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.registrations.ScheduleDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDayDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSaveDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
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
import java.util.Map;
import java.util.Set;

/**
 * Schedules: one row per schedule with the four punches of each day. On a change, what is not in the sheet (breaks,
 * flexible, day rollover) is kept.
 */
public final class SchedulesSheet extends Sheet {
    private static final String[] DAY_NAMES = {"Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"};
    private static final int DAYS = 7;

    private static final Column CODE = required("Código", "code", "número", "1");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "COMERCIAL 08-17");
    private static final Column TYPE = required("Tipo", "type", "Jornada, Compensa atraso ou Britânico", "Jornada");
    private static final Column WEEKLY_HOURS = optional("Jornada semanal", "weeklyHours", "HH:MM", "44:00");

    /** the columns of a day of the week: its type and the four punches */
    private record Day(Column type, Column start, Column mealStart, Column mealEnd, Column end) {
        static Day of(int i) {
            return new Day(
                    optional(
                            DAY_NAMES[i] + " tipo",
                            dayField(i, "Type"),
                            "Jornada, DSR, Compensado ou Livre (vazio: Jornada se tiver entrada, senão Livre)",
                            i == 0 ? "DSR" : i == 6 ? "Livre" : "Jornada"),
                    punch(i, "start", "entrada"),
                    punch(i, "mealStart", "saída refeição"),
                    punch(i, "mealEnd", "volta refeição"),
                    punch(i, "end", "saída"));
        }

        private static Column punch(int day, String part, String caption) {
            return optional(DAY_NAMES[day] + " " + caption, dayField(day, part), "HH:MM", example(day, part));
        }

        List<Column> punches() {
            return List.of(start, mealStart, mealEnd, end);
        }
    }

    private static final List<Day> WEEK = week();

    private static final Map<String, String> SCHEDULE_TYPES =
            Map.of("workday", "Jornada", "compensatesLateness", "Compensa atraso", "british", "Britânico");
    private static final Map<String, String> DAY_TYPES =
            Map.of("workday", "Jornada", "weeklyRest", "DSR", "compensated", "Compensado", "free", "Livre");
    /** a day the schedule did not have yet */
    private static final ScheduleDayDTO NO_DAY = new ScheduleDayDTO(
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, null, null, null, null, null, null);

    private final SheetServices s;

    public SchedulesSheet(SheetServices s) {
        super(
                "schedules",
                "Horários",
                "Cadastros",
                "Chave: Código. Uma linha por horário, com as quatro marcações de cada dia. Ao alterar, o que não está na planilha (café, flexível, virada) é mantido.",
                scheduleColumns());
        this.s = s;
    }

    private static List<Day> week() {
        List<Day> week = new ArrayList<>();
        for (int i = 0; i < DAYS; i++) week.add(Day.of(i));
        return List.copyOf(week);
    }

    private static List<Column> scheduleColumns() {
        List<Column> c = new ArrayList<>(List.of(CODE, DESCRIPTION, TYPE, WEEKLY_HOURS));
        for (Day d : WEEK) {
            c.add(d.type());
            c.addAll(d.punches());
        }
        return c;
    }

    private static String example(int day, String punch) {
        if (day == 0 || day == 6) return "";
        return switch (punch) {
            case "start" -> "08:00";
            case "mealStart" -> "12:00";
            case "mealEnd" -> "13:00";
            default -> "17:00";
        };
    }

    /** day0Type, day1Start, day1MealStart... */
    static String dayField(int day, String part) {
        return "day" + day + Character.toUpperCase(part.charAt(0)) + part.substring(1);
    }

    @Override
    public String readRole() {
        return Roles.ROLE_REGISTRATIONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_REGISTRATIONS_WRITE;
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ScheduleSummaryDTO m : SheetLists.schedules(s, x)) {
            ScheduleDTO h = s.schedules().getById(m.id());
            Line line = new Line()
                    .set(CODE, code(h.code()))
                    .set(DESCRIPTION, h.description())
                    .set(TYPE, SCHEDULE_TYPES.getOrDefault(String.valueOf(h.type()), ""))
                    .set(WEEKLY_HOURS, h.weeklyHours());
            List<ScheduleDayDTO> days = h.days() == null ? List.of() : h.days();
            for (int i = 0; i < days.size() && i < DAYS; i++) {
                ScheduleDayDTO d = days.get(i);
                Day columns = WEEK.get(i);
                line.set(columns.type(), DAY_TYPES.getOrDefault(String.valueOf(d.type()), ""))
                        .set(columns.start(), d.start())
                        .set(columns.mealStart(), d.mealStart())
                        .set(columns.mealEnd(), d.mealEnd())
                        .set(columns.end(), d.end());
            }
            out.add(line);
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(SheetLists.schedules(s, x), ScheduleSummaryDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        ScheduleSummaryDTO listed =
                SheetValues.find(SheetLists.schedules(s, x), m -> code(m.code()).equals(r.text(CODE)));
        ScheduleDTO c = listed == null ? null : s.schedules().getById(listed.id());
        Double code = SheetValues.number(r.text(CODE), "Código");
        String type = r.has(TYPE) ? scheduleType(r.text(TYPE)) : get(c, ScheduleDTO::type);
        if (!r.has(TYPE) && listed == null) throw new SheetException("Preencha \"Tipo\".");
        List<ScheduleDayDTO> currentDays = get(c, ScheduleDTO::days);
        ScheduleSaveDTO body = s.bridge()
                .valid(new ScheduleSaveDTO(
                        SheetValues.integer(code),
                        r.text(DESCRIPTION),
                        type,
                        r.textOr(WEEKLY_HOURS, get(c, ScheduleDTO::weeklyHours)),
                        get(c, ScheduleDTO::breakATime),
                        get(c, ScheduleDTO::breakBTime),
                        get(c, ScheduleDTO::singleFlexible),
                        get(c, ScheduleDTO::art71Time),
                        days(r, currentDays == null ? List.of() : currentDays, listed == null)));
        if (listed == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.SCHEDULES, body, () -> s.schedules()
                    .create(body, x.who()));
            x.forget(SheetLists.SCHEDULES);
            return Saved.CREATED;
        }
        int id = listed.id();
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.SCHEDULES, id), body, () -> s.schedules()
                .update(id, body));
        return Saved.UPDATED;
    }

    private static String scheduleType(String text) {
        String t = norm(text);
        if (t.startsWith("jorn")) return "workday";
        if (t.startsWith("comp")) return "compensatesLateness";
        return t.startsWith("brit") ? "british" : t;
    }

    /** the 7 days: the punches of the row over the current ones; a day that is not a workday keeps no punch */
    private static List<ScheduleDayDTO> days(Row r, List<ScheduleDayDTO> currentDays, boolean creating) {
        List<ScheduleDayDTO> days = new ArrayList<>(currentDays);
        while (days.size() < DAYS) days.add(NO_DAY);
        for (int i = 0; i < DAYS; i++) days.set(i, day(r, WEEK.get(i), days.get(i), creating));
        return days;
    }

    private static ScheduleDayDTO day(Row r, Day columns, ScheduleDayDTO d, boolean creating) {
        boolean touched = false;
        for (Column p : columns.punches()) touched |= r.has(p);
        String start = r.textOr(columns.start(), d.start());
        String mealStart = r.textOr(columns.mealStart(), d.mealStart());
        String mealEnd = r.textOr(columns.mealEnd(), d.mealEnd());
        String end = r.textOr(columns.end(), d.end());
        String type = d.type();
        String typed = norm(r.text(columns.type()));
        if (!typed.isEmpty()) type = dayType(typed);
        else if (creating || touched) {
            boolean hasStart = start != null && !start.isEmpty();
            type = hasStart ? "workday" : type != null ? type : "free";
        }
        if (!"workday".equals(type)) {
            if (!r.has(columns.start())) start = null;
            if (!r.has(columns.mealStart())) mealStart = null;
            if (!r.has(columns.mealEnd())) mealEnd = null;
            if (!r.has(columns.end())) end = null;
        }
        return new ScheduleDayDTO(
                d.index(),
                d.name(),
                type,
                d.workedHours(),
                d.deductedHours(),
                d.flexible(),
                d.breakA(),
                d.breakB(),
                d.art71(),
                start,
                d.startDay(),
                mealStart,
                d.mealStartDay(),
                mealEnd,
                d.mealEndDay(),
                end,
                d.endDay(),
                d.dayRollover(),
                d.dayRolloverDay(),
                d.flexibleStart(),
                d.flexibleStartDay(),
                d.flexibleEnd(),
                d.flexibleEndDay(),
                d.breakAStart(),
                d.breakAStartDay(),
                d.breakAEnd(),
                d.breakAEndDay(),
                d.breakBStart(),
                d.breakBStartDay(),
                d.breakBEnd(),
                d.breakBEndDay());
    }

    private static String dayType(String t) {
        if (t.startsWith("dsr")) return "weeklyRest";
        if (t.startsWith("comp")) return "compensated";
        return t.startsWith("liv") || t.startsWith("folg") ? "free" : "workday";
    }
}

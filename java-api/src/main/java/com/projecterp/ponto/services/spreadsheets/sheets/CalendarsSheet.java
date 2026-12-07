package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.calendars.CalendarDetailDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.dtos.calendars.HolidayDTO;
import com.projecterp.ponto.dtos.calendars.HolidayInputDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Action;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Key;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Result;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Calendars and holidays, one row per holiday. Importing REPLACES the holidays of the calendar with the ones of the sheet;
 * a calendar without holidays is one row with only the name.
 */
public final class CalendarsSheet extends Sheet {
    private static final String YEARLY_PREFIX = "2000";

    private static final Column CALENDAR = required("Calendário", "calendar", "nome do calendário", "MONTE ALTO - SP");
    private static final Column DATE = optional("Data", "date", "dd/mm/aaaa", "25/12/2026");
    private static final Column DESCRIPTION =
            optional("Feriado", "description", "nome do feriado (até 21 letras)", "NATAL");
    private static final Column REPEATS_YEARLY = optional("Repete todo ano", "repeatsYearly", "Sim ou Não", "Sim");
    private static final Column MUNICIPAL = optional("Municipal", "municipal", "Sim ou Não (feriado da cidade)", "Não");

    private static final Key<List<CalendarSummaryDTO>> CALENDARS = Key.of("calendars");

    private final SheetServices s;

    public CalendarsSheet(SheetServices s) {
        super(
                "calendars",
                "Calendários e feriados",
                "Cadastros",
                "Chave: nome do calendário. Uma linha por feriado. ATENÇÃO: ao importar, a lista de feriados do calendário passa a ser a da planilha (os que não estiverem nela saem). Calendário sem feriado: uma linha só com o nome.",
                List.of(CALENDAR, DATE, DESCRIPTION, REPEATS_YEARLY, MUNICIPAL));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_CALENDARS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_CALENDARS_WRITE;
    }

    @Override
    public boolean grouped() {
        return true;
    }

    private List<CalendarSummaryDTO> all(Context x) {
        return x.memo(CALENDARS, () -> s.calendars().list());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        int year = DateUtils.todayDate().getYear();
        for (CalendarSummaryDTO m : all(x)) {
            CalendarDetailDTO d = s.calendars().getById(m.id());
            List<HolidayDTO> holidays = d.holidays() == null ? List.of() : d.holidays();
            if (holidays.isEmpty()) out.add(new Line().set(CALENDAR, m.description()));
            for (HolidayDTO h : holidays) {
                String date = String.valueOf(h.date());
                boolean yearly = h.repeatsYearly();
                out.add(new Line()
                        .set(CALENDAR, m.description())
                        .set(
                                DATE,
                                SheetValues.brDate(
                                        yearly && date.startsWith(YEARLY_PREFIX) ? year + date.substring(4) : date))
                        .set(DESCRIPTION, h.description())
                        .set(REPEATS_YEARLY, SheetValues.yesNoText(h.repeatsYearly()))
                        .set(MUNICIPAL, ""));
            }
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CALENDAR);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), CalendarSummaryDTO::description);
    }

    @Override
    protected Saved save(Context x, Row r) {
        throw new IllegalStateException("calendars are saved by group");
    }

    /** the rows of each calendar together: its holidays become the ones of the sheet */
    @Override
    public List<Result> saveAll(Context x, List<Row> rows) {
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        List<Result> out = new ArrayList<>();
        for (Row r : rows) {
            if (!r.has(CALENDAR)) out.add(new Result(r.number(), "", Action.ERROR, "Preencha \"Calendário\"."));
            else
                groups.computeIfAbsent(norm(r.text(CALENDAR)), k -> new ArrayList<>())
                        .add(r);
        }
        for (List<Row> group : groups.values()) out.addAll(saveGroup(x, group));
        out.sort(Comparator.comparingInt(Result::row));
        return out;
    }

    private List<Result> saveGroup(Context x, List<Row> group) {
        String name = group.get(0).text(CALENDAR);
        List<Result> out = new ArrayList<>();
        try {
            List<HolidayInputDTO> holidays = holidays(group);
            CalendarSummaryDTO current =
                    SheetValues.find(all(x), m -> norm(m.description()).equals(norm(name)));
            CalendarSaveDTO body = s.bridge()
                    .valid(new CalendarSaveDTO(current == null ? name : current.description(), holidays, null));
            if (current == null)
                s.bridge().save(SheetRoutes.POST, SheetRoutes.CALENDARS, body, () -> s.calendars()
                        .create(body, x.who()));
            else {
                int id = current.id();
                s.bridge()
                        .save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.CALENDARS, id), body, () -> s.calendars()
                                .update(id, body, x.who()));
            }
            for (Row r : group) out.add(current == null ? Result.created(r, name) : Result.updated(r, name));
        } catch (RuntimeException e) {
            String message = message(e);
            for (Row r : group) out.add(new Result(r.number(), name, Action.ERROR, message));
        }
        return out;
    }

    private static List<HolidayInputDTO> holidays(List<Row> group) {
        List<HolidayInputDTO> holidays = new ArrayList<>();
        for (Row r : group) {
            if (!r.has(DATE) && !r.has(DESCRIPTION)) continue;
            if (!r.has(DATE) || !r.has(DESCRIPTION))
                throw new SheetException("Linha " + r.number() + ": preencha a data e o nome do feriado.");
            holidays.add(new HolidayInputDTO(
                    SheetValues.isoDate(r.text(DATE), "Data"),
                    r.text(DESCRIPTION),
                    Boolean.TRUE.equals(SheetValues.yesNo(r.text(REPEATS_YEARLY))),
                    Boolean.TRUE.equals(SheetValues.yesNo(r.text(MUNICIPAL)))));
        }
        return holidays;
    }
}

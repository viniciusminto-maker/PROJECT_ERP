package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;

import com.projecterp.ponto.dtos.personsextra.ToleranceDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceSaveDTO;
import com.projecterp.ponto.services.personsextra.TolerancesService;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Key;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Late or overtime tolerances. Key: code; at least one of the minutes. */
public final class TolerancesSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "1");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "10 MINUTOS");
    // the four moments: the minutes and whether they are deducted
    private static final Column ENTRY_MINUTES = minutes("Entrada", "entry");
    private static final Column ENTRY_DEDUCT = deduct("Entrada", "entry");
    private static final Column BREAK_MINUTES = minutes("Intervalo", "break");
    private static final Column BREAK_DEDUCT = deduct("Intervalo", "break");
    private static final Column EXIT_MINUTES = minutes("Saída", "exit");
    private static final Column EXIT_DEDUCT = deduct("Saída", "exit");
    private static final Column DAILY_MINUTES = minutes("Diária", "daily");
    private static final Column DAILY_DEDUCT = deduct("Diária", "daily");

    private final SheetServices s;
    private final String type;
    private final Key<List<ToleranceDTO>> cached;

    /** type: late or overtime (the type of /api/registrations/tolerances/{type}) */
    public TolerancesSheet(SheetServices s, String key, String title, String type) {
        super(
                key,
                title,
                "Cadastros",
                "Chave: Código. Preencha pelo menos um dos minutos.",
                List.of(
                        CODE,
                        DESCRIPTION,
                        ENTRY_MINUTES,
                        ENTRY_DEDUCT,
                        BREAK_MINUTES,
                        BREAK_DEDUCT,
                        EXIT_MINUTES,
                        EXIT_DEDUCT,
                        DAILY_MINUTES,
                        DAILY_DEDUCT));
        this.s = s;
        this.type = type;
        this.cached = Key.of(key);
    }

    private static Column minutes(String caption, String moment) {
        return optional(caption + " (min)", moment + "Minutes", "0 a 240", moment.equals("daily") ? "10" : "");
    }

    private static Column deduct(String caption, String moment) {
        return optional(caption + " abate", moment + "Deduct", "Sim ou Não", "");
    }

    @Override
    public String readRole() {
        return Roles.ROLE_REGISTRATIONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_REGISTRATIONS_WRITE;
    }

    private List<ToleranceDTO> all(Context x) {
        return x.memo(cached, () -> s.tolerances().list(TolerancesService.type(type)));
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ToleranceDTO m : all(x))
            out.add(new Line()
                    .set(CODE, code(m.code()))
                    .set(DESCRIPTION, m.description())
                    .set(ENTRY_MINUTES, code(m.entryMinutes()))
                    .set(ENTRY_DEDUCT, SheetValues.yesNoText(m.entryDeduct()))
                    .set(BREAK_MINUTES, code(m.breakMinutes()))
                    .set(BREAK_DEDUCT, SheetValues.yesNoText(m.breakDeduct()))
                    .set(EXIT_MINUTES, code(m.exitMinutes()))
                    .set(EXIT_DEDUCT, SheetValues.yesNoText(m.exitDeduct()))
                    .set(DAILY_MINUTES, code(m.dailyMinutes()))
                    .set(DAILY_DEDUCT, SheetValues.yesNoText(m.dailyDeduct())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), ToleranceDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        ToleranceDTO current = SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE)));
        Double code = SheetValues.number(r.text(CODE), "Código");
        Double entryMinutes = number(r, ENTRY_MINUTES);
        Boolean entryDeduct = deduct(r, ENTRY_DEDUCT, get(current, ToleranceDTO::entryDeduct));
        Double breakMinutes = number(r, BREAK_MINUTES);
        Boolean breakDeduct = deduct(r, BREAK_DEDUCT, get(current, ToleranceDTO::breakDeduct));
        Double exitMinutes = number(r, EXIT_MINUTES);
        Boolean exitDeduct = deduct(r, EXIT_DEDUCT, get(current, ToleranceDTO::exitDeduct));
        Double dailyMinutes = number(r, DAILY_MINUTES);
        Boolean dailyDeduct = deduct(r, DAILY_DEDUCT, get(current, ToleranceDTO::dailyDeduct));
        ToleranceSaveDTO body = s.bridge()
                .valid(new ToleranceSaveDTO(
                        get(current, ToleranceDTO::id),
                        SheetValues.integer(code),
                        r.text(DESCRIPTION),
                        minutes(r, ENTRY_MINUTES, entryMinutes, get(current, ToleranceDTO::entryMinutes)),
                        entryDeduct,
                        minutes(r, BREAK_MINUTES, breakMinutes, get(current, ToleranceDTO::breakMinutes)),
                        breakDeduct,
                        minutes(r, EXIT_MINUTES, exitMinutes, get(current, ToleranceDTO::exitMinutes)),
                        exitDeduct,
                        minutes(r, DAILY_MINUTES, dailyMinutes, get(current, ToleranceDTO::dailyMinutes)),
                        dailyDeduct));
        s.bridge().save(SheetRoutes.POST, SheetRoutes.tolerances(type), body, () -> s.tolerances()
                .save(TolerancesService.type(type), body, x.who()));
        x.forget(cached);
        return current == null ? Saved.CREATED : Saved.UPDATED;
    }

    private static Double number(Row r, Column c) {
        return r.has(c) ? SheetValues.number(r.text(c), c.title()) : null;
    }

    private static Boolean deduct(Row r, Column c, Boolean current) {
        return r.has(c) ? SheetValues.yesNo(r.text(c)) : current;
    }

    private static Integer minutes(Row r, Column c, Double filled, Integer current) {
        return r.has(c) ? SheetValues.integer(filled) : current;
    }
}

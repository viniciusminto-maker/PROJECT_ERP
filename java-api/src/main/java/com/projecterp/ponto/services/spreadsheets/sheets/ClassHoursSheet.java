package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;

import com.projecterp.ponto.dtos.classhours.ClassHourDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourSaveDTO;
import com.projecterp.ponto.dtos.registrations.EventDTO;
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
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Class hours (teachers). Key: code; the events go by the code of the events registration. */
public final class ClassHoursSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "1");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "1ª AULA MANHÃ");
    private static final Column START = required("Início", "start", "HH:MM", "07:00");
    private static final Column END = required("Fim", "end", "HH:MM", "07:50");
    private static final Column MINUTES = required("Tempo (min)", "minutes", "duração da aula em minutos", "50");
    private static final Column LATE_TOLERANCE = optional("Tolerância atraso (min)", "lateTolerance", "", "5");
    private static final Column EARLY_LEAVE_TOLERANCE =
            optional("Tolerância saída (min)", "earlyLeaveTolerance", "", "5");
    private static final Column MINIMUM_PRESENCE = optional("Presença mínima (%)", "minimumPresence", "0 a 100", "");
    private static final Column DEDUCTS_LATENESS = optional("Desconta atraso", "deductsLateness", "Sim ou Não", "");
    private static final Column SINGLE_LATENESS = optional("Atraso único", "singleLateness", "Sim ou Não", "");
    private static final Column BONUS = optional("Prêmio", "bonus", "Sim ou Não", "");
    private static final Column BONUS_FACTOR = optional("Fator do prêmio", "bonusFactor", "", "");
    // the events, by the code of the events registration
    private static final Column GIVEN_EVENT =
            required("Evento aula dada (código)", "givenEvent", "código do evento", "");
    private static final Column NOT_GIVEN_EVENT =
            required("Evento aula não dada (código)", "notGivenEvent", "código do evento", "");
    private static final Column ABSENCE_EVENT =
            required("Evento falta (código)", "absenceEvent", "código do evento", "");
    private static final Column BONUS_EVENT =
            optional("Evento prêmio (código)", "bonusEvent", "código do evento (se tiver prêmio)", "");

    private static final Key<List<ClassHourDTO>> CLASS_HOURS = Key.of("classHours");
    private static final Key<List<EventDTO>> ACTIVE_EVENTS = Key.of("activeEvents");

    private final SheetServices s;

    public ClassHoursSheet(SheetServices s) {
        super(
                "classHours",
                "Hora-aula",
                "Cadastros",
                "Chave: Código. Os eventos vão pelo código do cadastro de eventos.",
                List.of(
                        CODE,
                        DESCRIPTION,
                        START,
                        END,
                        MINUTES,
                        LATE_TOLERANCE,
                        EARLY_LEAVE_TOLERANCE,
                        MINIMUM_PRESENCE,
                        DEDUCTS_LATENESS,
                        SINGLE_LATENESS,
                        BONUS,
                        BONUS_FACTOR,
                        GIVEN_EVENT,
                        NOT_GIVEN_EVENT,
                        ABSENCE_EVENT,
                        BONUS_EVENT));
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

    private List<ClassHourDTO> all(Context x) {
        return x.memo(CLASS_HOURS, () -> s.classHours().list());
    }

    private List<EventDTO> events(Context x) {
        return x.memo(ACTIVE_EVENTS, () -> s.registrationLookups().events());
    }

    private String eventCode(Context x, Integer id) {
        return SheetValues.codeById(events(x), EventDTO::id, EventDTO::code, id);
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ClassHourDTO m : all(x))
            out.add(new Line()
                    .set(CODE, code(m.code()))
                    .set(DESCRIPTION, m.description())
                    .set(START, m.start())
                    .set(END, m.end())
                    .set(MINUTES, m.minutes())
                    .set(LATE_TOLERANCE, m.lateTolerance())
                    .set(EARLY_LEAVE_TOLERANCE, m.earlyLeaveTolerance())
                    .set(MINIMUM_PRESENCE, m.minimumPresence())
                    .set(DEDUCTS_LATENESS, SheetValues.yesNoText(m.deductsLateness()))
                    .set(SINGLE_LATENESS, SheetValues.yesNoText(m.singleLateness()))
                    .set(BONUS, SheetValues.yesNoText(m.bonus()))
                    .set(BONUS_FACTOR, m.bonusFactor())
                    .set(GIVEN_EVENT, eventCode(x, m.givenEventId()))
                    .set(NOT_GIVEN_EVENT, eventCode(x, m.notGivenEventId()))
                    .set(ABSENCE_EVENT, eventCode(x, m.absenceEventId()))
                    .set(BONUS_EVENT, eventCode(x, m.bonusEventId())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), ClassHourDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        ClassHourDTO c = SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE)));
        // the filled columns, read in the order of the columns
        Double code = number(r, CODE);
        Double minutes = number(r, MINUTES);
        Double lateTolerance = number(r, LATE_TOLERANCE);
        Double earlyLeaveTolerance = number(r, EARLY_LEAVE_TOLERANCE);
        Double minimumPresence = number(r, MINIMUM_PRESENCE);
        Boolean deductsLateness = flag(r, DEDUCTS_LATENESS, get(c, ClassHourDTO::deductsLateness));
        Boolean singleLateness = flag(r, SINGLE_LATENESS, get(c, ClassHourDTO::singleLateness));
        Boolean bonus = flag(r, BONUS, get(c, ClassHourDTO::bonus));
        Double bonusFactor = number(r, BONUS_FACTOR);
        Integer givenEventId = event(x, r, GIVEN_EVENT, "Evento aula dada", get(c, ClassHourDTO::givenEventId));
        Integer notGivenEventId =
                event(x, r, NOT_GIVEN_EVENT, "Evento aula não dada", get(c, ClassHourDTO::notGivenEventId));
        Integer absenceEventId = event(x, r, ABSENCE_EVENT, "Evento falta", get(c, ClassHourDTO::absenceEventId));
        Integer bonusEventId = event(x, r, BONUS_EVENT, "Evento prêmio", get(c, ClassHourDTO::bonusEventId));
        BigDecimal factor = r.has(BONUS_FACTOR) ? SheetValues.decimal(bonusFactor) : get(c, ClassHourDTO::bonusFactor);
        ClassHourSaveDTO body = s.bridge()
                .valid(new ClassHourSaveDTO(
                        whole(r, CODE, code, get(c, ClassHourDTO::code)),
                        r.textOr(DESCRIPTION, get(c, ClassHourDTO::description)),
                        r.textOr(START, get(c, ClassHourDTO::start)),
                        r.textOr(END, get(c, ClassHourDTO::end)),
                        whole(r, MINUTES, minutes, get(c, ClassHourDTO::minutes)),
                        whole(r, LATE_TOLERANCE, lateTolerance, get(c, ClassHourDTO::lateTolerance)),
                        whole(r, EARLY_LEAVE_TOLERANCE, earlyLeaveTolerance, get(c, ClassHourDTO::earlyLeaveTolerance)),
                        whole(r, MINIMUM_PRESENCE, minimumPresence, get(c, ClassHourDTO::minimumPresence)),
                        deductsLateness,
                        singleLateness,
                        bonus,
                        factor,
                        givenEventId,
                        notGivenEventId,
                        absenceEventId,
                        bonusEventId));
        if (c == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.CLASS_HOURS, body, () -> s.classHours()
                    .create(body));
            x.forget(CLASS_HOURS);
            return Saved.CREATED;
        }
        int id = c.id();
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.CLASS_HOURS, id), body, () -> s.classHours()
                .update(id, body));
        return Saved.UPDATED;
    }

    private static Double number(Row r, Column c) {
        return r.has(c) ? SheetValues.number(r.text(c), c.title()) : null;
    }

    private static Integer whole(Row r, Column c, Double filled, Integer current) {
        return r.has(c) ? SheetValues.integer(filled) : current;
    }

    private static Boolean flag(Row r, Column c, Boolean current) {
        return r.has(c) ? SheetValues.yesNo(r.text(c)) : current;
    }

    private Integer event(Context x, Row r, Column c, String caption, Integer current) {
        return r.has(c) ? SheetValues.idByCode(events(x), EventDTO::code, EventDTO::id, r.text(c), caption) : current;
    }
}

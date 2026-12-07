package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;

import com.projecterp.ponto.dtos.events.EventDetailDTO;
import com.projecterp.ponto.dtos.events.EventItemDTO;
import com.projecterp.ponto.dtos.events.EventSaveDTO;
import com.projecterp.ponto.dtos.events.SummaryDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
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
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Events (with the summary/payroll event by its code). Key: code. */
public final class EventsSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "500");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "HORA EXTRA 60%");
    private static final Column FACTOR = optional("Fator", "factor", "0 a 99 (ex.: 1,6)", "1,6");
    private static final Column CATEGORY = optional("Categoria", "category", "DN, NN, DE, DC, FA, DP ou vazio", "DE");
    // the Yes/No flags
    private static final Column HOURLY_DSR = flag("DSR horista", "hourlyDsr");
    private static final Column MONTHLY_DSR = flag("DSR mensalista", "monthlyDsr");
    private static final Column INTERN_DSR = flag("DSR estagiário", "internDsr");
    private static final Column TEACHER_DSR = flag("DSR professor", "teacherDsr");
    private static final Column MIRROR = flag("No espelho", "mirror");
    private static final Column WEB = flag("Web", "web");
    private static final Column MONETARY = flag("Monetário", "monetary");
    private static final Column MEDICAL_CERTIFICATE = flag("Atestado", "medicalCertificate");
    private static final Column MIRROR_TEXT =
            optional("Texto no espelho", "mirrorText", "até 30 letras (obrigatório se No espelho = Sim)", "");
    private static final Column SUMMARY =
            optional("Resumo (código)", "summary", "código do evento de resumo/folha", "");

    private static final Key<List<EventItemDTO>> EVENTS = Key.of("events");
    private static final Key<List<SummaryDTO>> SUMMARIES = Key.of("summaries");

    private final SheetServices s;

    public EventsSheet(SheetServices s) {
        super(
                "events",
                "Eventos",
                "Cadastros",
                "Chave: Código.",
                List.of(
                        CODE,
                        DESCRIPTION,
                        FACTOR,
                        CATEGORY,
                        HOURLY_DSR,
                        MONTHLY_DSR,
                        INTERN_DSR,
                        TEACHER_DSR,
                        MIRROR,
                        WEB,
                        MONETARY,
                        MEDICAL_CERTIFICATE,
                        MIRROR_TEXT,
                        SUMMARY));
        this.s = s;
    }

    private static Column flag(String title, String field) {
        return optional(title, field, "Sim ou Não", "");
    }

    @Override
    public String readRole() {
        return Roles.ROLE_REGISTRATIONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_REGISTRATIONS_WRITE;
    }

    private List<EventItemDTO> all(Context x) {
        return x.memo(EVENTS, () -> s.events().list().items());
    }

    private List<SummaryDTO> summaries(Context x) {
        return x.memo(SUMMARIES, () -> s.events().summaries());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (EventItemDTO m : all(x)) {
            EventDetailDTO e = s.events().get(m.id());
            out.add(new Line()
                    .set(CODE, code(e.code()))
                    .set(DESCRIPTION, e.description())
                    .set(FACTOR, e.factor())
                    .set(CATEGORY, e.category())
                    .set(MIRROR_TEXT, e.mirrorText())
                    .set(SUMMARY, SheetValues.codeById(summaries(x), SummaryDTO::id, SummaryDTO::code, e.summaryId()))
                    .set(HOURLY_DSR, SheetValues.yesNoText(e.hourlyDsr()))
                    .set(MONTHLY_DSR, SheetValues.yesNoText(e.monthlyDsr()))
                    .set(INTERN_DSR, SheetValues.yesNoText(e.internDsr()))
                    .set(TEACHER_DSR, SheetValues.yesNoText(e.teacherDsr()))
                    .set(MIRROR, SheetValues.yesNoText(e.mirror()))
                    .set(WEB, SheetValues.yesNoText(e.web()))
                    .set(MONETARY, SheetValues.yesNoText(e.monetary()))
                    .set(MEDICAL_CERTIFICATE, SheetValues.yesNoText(e.medicalCertificate())));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), EventItemDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        EventItemDTO listed = SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE)));
        EventDetailDTO current = listed == null ? null : s.events().get(listed.id());
        EventSaveDTO body = s.bridge().valid(body(x, r, current));
        if (listed == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.EVENTS, body, () -> s.events()
                    .create(body));
            x.forget(EVENTS);
            return Saved.CREATED;
        }
        int id = listed.id();
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.EVENTS, id), body, () -> s.events()
                .update(id, body));
        return Saved.UPDATED;
    }

    /** the row over the registered event: code and description always, the other columns when filled */
    private EventSaveDTO body(Context x, Row r, EventDetailDTO c) {
        Double code = SheetValues.number(r.text(CODE), "Código");
        BigDecimal factor =
                r.has(FACTOR) ? SheetValues.decimal(factor(r.text(FACTOR))) : get(c, EventDetailDTO::factor);
        String category =
                r.has(CATEGORY) ? r.text(CATEGORY).toUpperCase(Locale.ROOT) : get(c, EventDetailDTO::category);
        Boolean hourlyDsr = flag(r, HOURLY_DSR, get(c, EventDetailDTO::hourlyDsr));
        Boolean monthlyDsr = flag(r, MONTHLY_DSR, get(c, EventDetailDTO::monthlyDsr));
        Boolean internDsr = flag(r, INTERN_DSR, get(c, EventDetailDTO::internDsr));
        Boolean teacherDsr = flag(r, TEACHER_DSR, get(c, EventDetailDTO::teacherDsr));
        Boolean mirror = flag(r, MIRROR, get(c, EventDetailDTO::mirror));
        Boolean web = flag(r, WEB, get(c, EventDetailDTO::web));
        Boolean monetary = flag(r, MONETARY, get(c, EventDetailDTO::monetary));
        Boolean medicalCertificate = flag(r, MEDICAL_CERTIFICATE, get(c, EventDetailDTO::medicalCertificate));
        String mirrorText = r.textOr(MIRROR_TEXT, get(c, EventDetailDTO::mirrorText));
        Integer summaryId = r.has(SUMMARY) ? summaryId(x, r.text(SUMMARY)) : get(c, EventDetailDTO::summaryId);
        return new EventSaveDTO(
                SheetValues.integer(code),
                r.text(DESCRIPTION),
                factor,
                category,
                hourlyDsr,
                monthlyDsr,
                internDsr,
                teacherDsr,
                mirror,
                mirrorText,
                web,
                monetary,
                medicalCertificate,
                summaryId,
                // the categories are not in the sheet: a new event takes the description's, an update keeps them
                null,
                null);
    }

    private static Boolean flag(Row r, Column c, Boolean current) {
        return r.has(c) ? SheetValues.yesNo(r.text(c)) : current;
    }

    private Integer summaryId(Context x, String summaryCode) {
        for (SummaryDTO m : summaries(x)) if (code(m.code()).equalsIgnoreCase(summaryCode)) return m.id();
        throw new SheetException("Resumo de código " + summaryCode + " não está cadastrado(a).");
    }

    /** the factor as the events registration always read the text: the first comma is the decimal point (1,6 = 1.6) */
    static Double factor(String text) {
        Double f = SheetValues.plainNumber(text.replaceFirst(",", "."));
        if (f == null) throw new SheetException("Fator inválido (ex.: 1,60 para hora extra 60%).");
        return f;
    }
}

package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;

import com.projecterp.ponto.dtos.registrations.ParameterSummaryDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.SimplePercentagesDTO;
import com.projecterp.ponto.dtos.registrations.SimplePercentagesInputDTO;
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
import java.util.Map;
import java.util.Set;

/**
 * Calculation parameters by the simple mode: creates new ones (from an existing one of the same mode). An existing
 * parameter is not changed by the sheet: it is adjusted on the screen, where all the rules are.
 */
public final class ParametersSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "10");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "BANCO DE HORAS");
    private static final Column MODE =
            required("Modalidade", "mode", "Banco de horas, Hora extra ou Compensação mensal", "Banco de horas");
    private static final Column WEEKDAYS_PERCENT =
            optional("% extra semana", "weekdaysPercent", "50 a 300 (hora extra)", "");
    private static final Column SATURDAY_PERCENT =
            optional("% extra sábado", "saturdayPercent", "50 a 300 (hora extra)", "");
    private static final Column SUNDAY_PERCENT =
            optional("% extra domingo", "sundayPercent", "50 a 300 (hora extra)", "");
    private static final Column WEEKLY_REST_BANK =
            optional("DSR no banco", "weeklyRestBank", "he100, bh100 ou bh11", "");
    private static final Column WEEKLY_REST_COMPENSATION =
            optional("DSR na compensação", "weeklyRestCompensation", "pagar100 ou comp11", "");

    private static final Map<String, String> MODES =
            Map.of("bank", "Banco de horas", "overtime", "Hora extra", "compensation", "Compensação mensal");
    /** the short codes people type -> the values of the contract */
    private static final Map<String, String> WEEKLY_REST_BANK_CODES =
            Map.of("he100", "overtime100", "bh100", "bank100", "bh11", "bank");

    private static final Map<String, String> WEEKLY_REST_COMPENSATION_CODES =
            Map.of("pagar100", "pay100", "comp11", "compensation");
    private static final double DEFAULT_WEEKDAYS = 50.0;
    private static final double DEFAULT_SATURDAY = 60.0;
    private static final double DEFAULT_SUNDAY = 100.0;

    private static final Key<List<ParameterSummaryDTO>> PARAMETERS = Key.of("parameters");

    private final SheetServices s;

    public ParametersSheet(SheetServices s) {
        super(
                "parameters",
                "Parâmetros",
                "Cadastros",
                "Chave: Código. Cria parâmetros novos pelo modo simples (partindo de um existente da mesma modalidade). Um parâmetro que já existe não é alterado pela planilha: ajuste na tela, onde estão todas as regras.",
                List.of(
                        CODE,
                        DESCRIPTION,
                        MODE,
                        WEEKDAYS_PERCENT,
                        SATURDAY_PERCENT,
                        SUNDAY_PERCENT,
                        WEEKLY_REST_BANK,
                        WEEKLY_REST_COMPENSATION));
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

    private List<ParameterSummaryDTO> all(Context x) {
        return x.memo(PARAMETERS, () -> s.parameters().list());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ParameterSummaryDTO m : all(x)) {
            Line line = new Line().set(CODE, code(m.code())).set(DESCRIPTION, m.description());
            try {
                simpleView(line, s.simpleParameters().get(m.id()));
            } catch (RuntimeException e) { // ApiErrorException or a rule the simple view cannot read
                // a parameter with rules the simple mode does not read: only code and description
            }
            out.add(line);
        }
        return out;
    }

    private static void simpleView(Line line, SimpleParameterDTO simple) {
        String mode = simple.mode() == null ? "" : simple.mode();
        line.set(MODE, MODES.getOrDefault(mode, mode.equals("other") ? "Outro (ajustado na tela)" : mode));
        SimplePercentagesDTO percentages = simple.percentages();
        if (mode.equals("overtime")) {
            line.set(WEEKDAYS_PERCENT, percentages == null ? null : percentages.weekdays());
            line.set(SATURDAY_PERCENT, percentages == null ? null : percentages.saturday());
            line.set(SUNDAY_PERCENT, percentages == null ? null : percentages.sunday());
        }
        if (mode.equals("bank"))
            line.set(WEEKLY_REST_BANK, SheetValues.sheetCode(WEEKLY_REST_BANK_CODES, simple.weeklyRestBank()));
        if (mode.equals("compensation"))
            line.set(
                    WEEKLY_REST_COMPENSATION,
                    SheetValues.sheetCode(WEEKLY_REST_COMPENSATION_CODES, simple.weeklyRestCompensation()));
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), ParameterSummaryDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION, MODE);
        if (SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE))) != null)
            return Saved.unchanged("parâmetro já existe (ajuste pela tela)");
        Double weekdays = orDefault(SheetValues.number(r.text(WEEKDAYS_PERCENT), "% semana"), DEFAULT_WEEKDAYS);
        Double saturday = orDefault(SheetValues.number(r.text(SATURDAY_PERCENT), "% sábado"), DEFAULT_SATURDAY);
        Double sunday = orDefault(SheetValues.number(r.text(SUNDAY_PERCENT), "% domingo"), DEFAULT_SUNDAY);
        Double code = SheetValues.number(r.text(CODE), "Código");
        String bank = r.has(WEEKLY_REST_BANK) ? r.text(WEEKLY_REST_BANK) : "he100";
        String compensation = r.has(WEEKLY_REST_COMPENSATION) ? r.text(WEEKLY_REST_COMPENSATION) : "pagar100";
        SimpleParameterSaveDTO body = s.bridge()
                .valid(new SimpleParameterSaveDTO(
                        SheetValues.integer(code),
                        r.text(DESCRIPTION),
                        mode(r.text(MODE)),
                        new SimplePercentagesInputDTO(
                                SheetValues.decimal(weekdays),
                                SheetValues.decimal(saturday),
                                SheetValues.decimal(sunday)),
                        WEEKLY_REST_BANK_CODES.getOrDefault(bank, r.text(WEEKLY_REST_BANK)),
                        WEEKLY_REST_COMPENSATION_CODES.getOrDefault(compensation, r.text(WEEKLY_REST_COMPENSATION))));
        s.bridge().save(SheetRoutes.POST, SheetRoutes.SIMPLE_PARAMETERS, body, () -> s.simpleParameters()
                .save(body, 0, x.who()));
        x.forget(PARAMETERS);
        return Saved.CREATED;
    }

    private static String mode(String text) {
        String m = SheetValues.norm(text);
        if (m.startsWith("banco")) return "bank";
        if (m.startsWith("hora") || m.startsWith("extra")) return "overtime";
        return m.startsWith("comp") ? "compensation" : m;
    }

    /** an empty or zero percentage takes the default, as always */
    static Double orDefault(Double v, double fallback) {
        return v == null || v == 0 ? fallback : v;
    }
}

package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;

import com.projecterp.ponto.dtos.persons.LookupCreateDTO;
import com.projecterp.ponto.dtos.persons.LookupItemDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A support list of the person form (departments, cost centers, job titles, locations). Key: code; only new codes are
 * included (the description of an existing one is changed on the screen).
 */
public final class LookupListSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "número", "10");

    private final SheetServices s;
    private final String list;
    private final Column description;

    /**
     * @param key the sheet key, which is also the list of /api/lookups and the type of its creation
     * @param title the name of the registration (PT-BR)
     */
    public LookupListSheet(SheetServices s, String key, String title) {
        this(s, key, title, descriptionColumn(title));
    }

    private LookupListSheet(SheetServices s, String key, String title, Column description) {
        super(
                key,
                title,
                "Cadastros",
                "Chave: Código. Só inclui os códigos novos; para mudar a descrição de um que já existe, use a tela.",
                List.of(CODE, description));
        this.s = s;
        this.list = key;
        this.description = description;
    }

    private static Column descriptionColumn(String title) {
        return required(
                "Descrição",
                "description",
                "",
                title.toUpperCase(Locale.ROOT).replace("S DE", " DE").replaceAll("S$", ""));
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PERSONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_PERSONS_WRITE;
    }

    private List<LookupItemDTO> all(Context x) {
        return SheetLists.lookup(s, x, list);
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (LookupItemDTO m : all(x)) {
            String label = m.label() == null ? "" : m.label();
            out.add(new Line().set(CODE, code(m.code())).set(description, label.replaceFirst("^\\d+\\s*[-–]\\s*", "")));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), LookupItemDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, description);
        if (SheetValues.find(all(x), m -> code(m.code()).equals(r.text(CODE))) != null)
            return Saved.unchanged("já cadastrado");
        Double code = SheetValues.number(r.text(CODE), "Código");
        LookupCreateDTO body = s.bridge().valid(new LookupCreateDTO(SheetValues.integer(code), r.text(description)));
        s.bridge().save(SheetRoutes.POST, SheetRoutes.lookup(list), body, () -> s.lookups()
                .create(list, body, x.who()));
        x.forget(SheetLists.LOOKUPS);
        return Saved.CREATED;
    }
}

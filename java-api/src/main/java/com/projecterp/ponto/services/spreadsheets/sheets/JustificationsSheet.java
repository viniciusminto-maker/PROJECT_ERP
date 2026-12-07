package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;

import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.JustificationSaveDTO;
import com.projecterp.ponto.dtos.persons.JustificationSavedDTO;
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

/** Punch or allowance justifications. Key: the description (the system numbers them); an existing one is not repeated. */
public final class JustificationsSheet extends Sheet {
    private static final Column CODE = optional("Código", "code", "só leitura: o sistema numera", "");

    private final SheetServices s;
    private final String type;
    private final Column description;
    private final Key<List<JustificationDTO>> cached;

    /** type: punch or allowance (the type of /api/justifications/{type}) */
    public JustificationsSheet(SheetServices s, String key, String title, String type) {
        this(s, key, title, type, descriptionColumn(type));
    }

    private JustificationsSheet(SheetServices s, String key, String title, String type, Column description) {
        super(
                key,
                title,
                "Cadastros",
                "Chave: Descrição (o código é dado pelo sistema). Descrição que já existe não é repetida.",
                List.of(description, CODE));
        this.s = s;
        this.type = type;
        this.description = description;
        this.cached = Key.of(key);
    }

    private static Column descriptionColumn(String type) {
        return required(
                "Descrição",
                "description",
                "pelo menos 3 letras",
                type.equals("allowance") ? "CONSULTA MEDICA" : "ESQUECEU DE MARCAR");
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PERSONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_PERSONS_WRITE;
    }

    private List<JustificationDTO> all(Context x) {
        return x.memo(cached, () -> s.lookups().justifications(type));
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (JustificationDTO m : all(x))
            out.add(new Line().set(description, m.description()).set(CODE, SheetValues.code(m.code())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(description);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), JustificationDTO::description);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, description);
        JustificationSaveDTO body = s.bridge().valid(new JustificationSaveDTO(r.text(description)));
        JustificationSavedDTO saved = s.bridge()
                .save(SheetRoutes.POST, SheetRoutes.justifications(type), body, () -> s.lookups()
                        .createJustification(type, body, x.who()));
        return saved.alreadyExisted() ? Saved.unchanged("já cadastrada") : Saved.CREATED;
    }
}

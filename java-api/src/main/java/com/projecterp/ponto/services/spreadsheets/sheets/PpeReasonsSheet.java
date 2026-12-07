package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;

import com.projecterp.ponto.dtos.ppe.ReasonDTO;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.List;

/** PPE reasons: export only (they come ready in the system). */
public final class PpeReasonsSheet extends ExportOnlySheet {
    private static final String[] TYPES = {"Entrega", "Devolução", "Perda", "Descarte"};

    private static final Column CODE = optional("Código", "code", "", "");
    private static final Column DESCRIPTION = optional("Descrição", "description", "", "");
    private static final Column TYPE = optional("Tipo", "type", "Entrega, Devolução, Perda ou Descarte", "");
    private static final Column RETURNS_TO_STOCK = optional("Volta ao estoque", "returnsToStock", "", "");
    private static final Column ACTIVE = optional("Ativo", "active", "", "");

    private final SheetServices s;

    public PpeReasonsSheet(SheetServices s) {
        super(
                "ppeReasons",
                "EPI · Motivos",
                "Materiais e EPIs",
                "Só exportação: os motivos vêm prontos no sistema.",
                List.of(CODE, DESCRIPTION, TYPE, RETURNS_TO_STOCK, ACTIVE));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PPE_READ;
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ReasonDTO m : s.ppe().support().reasons()) {
            int type = m.type();
            out.add(new Line()
                    .set(CODE, SheetValues.code(m.code()))
                    .set(DESCRIPTION, m.description())
                    .set(TYPE, type >= 0 && type < TYPES.length ? TYPES[type] : "")
                    .set(RETURNS_TO_STOCK, SheetValues.yesNoText(m.returnsToStock()))
                    .set(ACTIVE, SheetValues.yesNoText(m.active())));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }
}

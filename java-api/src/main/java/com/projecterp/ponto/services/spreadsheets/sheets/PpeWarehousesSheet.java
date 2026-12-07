package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;

import com.projecterp.ponto.dtos.ppe.WarehouseDTO;
import com.projecterp.ponto.dtos.ppe.WarehouseSaveDTO;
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

/** PPE warehouses (stocks). Key: code. */
public final class PpeWarehousesSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "texto (até 30)", "2");
    private static final Column DESCRIPTION = required("Nome", "description", "", "ALMOXARIFADO FILIAL");
    private static final Column ACTIVE = optional("Ativo", "active", "Sim ou Não (vazio = Sim)", "Sim");

    private static final Key<List<WarehouseDTO>> WAREHOUSES = Key.of("ppeWarehouses");

    private final SheetServices s;

    public PpeWarehousesSheet(SheetServices s) {
        super(
                "ppeWarehouses",
                "EPI · Almoxarifados (estoques)",
                "Materiais e EPIs",
                "Chave: Código.",
                List.of(CODE, DESCRIPTION, ACTIVE));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PPE_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_PPE_WRITE;
    }

    private List<WarehouseDTO> all(Context x) {
        return x.memo(WAREHOUSES, () -> s.ppe().support().warehouses());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (WarehouseDTO m : all(x))
            out.add(new Line()
                    .set(CODE, m.code())
                    .set(DESCRIPTION, m.description())
                    .set(ACTIVE, SheetValues.yesNoText(m.active())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), WarehouseDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        boolean already = existing(x).contains(SheetValues.norm(r.text(CODE)));
        boolean active = !Boolean.FALSE.equals(SheetValues.yesNo(r.text(ACTIVE)));
        WarehouseSaveDTO body = s.bridge().valid(new WarehouseSaveDTO(r.text(CODE), r.text(DESCRIPTION), active));
        s.bridge().save(SheetRoutes.POST, SheetRoutes.PPE_WAREHOUSE, body, () -> s.ppe()
                .saveWarehouse(body));
        return already ? Saved.UPDATED : Saved.CREATED;
    }
}

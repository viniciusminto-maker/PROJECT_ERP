package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MaterialSaveDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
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
import java.util.Set;

/** PPE materials. Key: code. The CA is checked in the official MTE registry (CA manual = Sim for a CA outside it). */
public final class PpeMaterialsSheet extends Sheet {
    private static final Column CODE = required("Código", "code", "texto (até 40)", "LUVA01");
    private static final Column DESCRIPTION = required("Descrição", "description", "", "LUVA DE VAQUETA");
    private static final Column TYPE = optional("Tipo", "type", "EPI, UNIFORME, FERRAMENTA ou MATERIAL", "EPI");
    private static final Column CA_NUMBER = optional("CA", "caNumber", "número do CA", "");
    private static final Column CA_MANUAL = optional("CA manual", "caManual", "Sim para CA fora da base oficial", "");
    private static final Column CA_VALID_UNTIL =
            optional("Validade do CA", "caValidUntil", "dd/mm/aaaa (CA manual)", "");
    private static final Column CA_MANUFACTURER = optional("Fabricante", "caManufacturer", "", "");
    private static final Column REPLACEMENT_DAYS = optional("Troca (dias)", "replacementDays", "", "90");
    private static final Column UNIT_PRICE = optional("Valor unitário", "unitPrice", "", "12,50");
    private static final Column MINIMUM_STOCK = optional("Estoque mínimo", "minimumStock", "", "10");
    private static final Column MAX_REQUEST = optional("Máximo por requisição", "maxRequest", "", "");
    private static final Column CONTROLS_STOCK =
            optional("Controla estoque", "controlsStock", "Sim ou Não (vazio = Sim)", "Sim");
    private static final Column ACTIVE = optional("Ativo", "active", "Sim ou Não (vazio = Sim)", "Sim");

    private final SheetServices s;

    public PpeMaterialsSheet(SheetServices s) {
        super(
                "ppeMaterials",
                "EPI · Materiais",
                "Materiais e EPIs",
                "Chave: Código. O CA é conferido na base oficial do MTE (CA manual = Sim para um CA fora dela).",
                List.of(
                        CODE,
                        DESCRIPTION,
                        TYPE,
                        CA_NUMBER,
                        CA_MANUAL,
                        CA_VALID_UNTIL,
                        CA_MANUFACTURER,
                        REPLACEMENT_DAYS,
                        UNIT_PRICE,
                        MINIMUM_STOCK,
                        MAX_REQUEST,
                        CONTROLS_STOCK,
                        ACTIVE));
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

    /** a CA outside the official registry (the "CA manual" of the save) */
    private static boolean caManual(MaterialDTO m) {
        return m.caNumber() != null && !m.caNumber().isEmpty() && !m.caOfficial();
    }

    private static String type(PpeMaterialType t) {
        return t == null ? null : t.api();
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (MaterialDTO m : SheetLists.ppeMaterials(s, x))
            out.add(new Line()
                    .set(CODE, m.code())
                    .set(DESCRIPTION, m.description())
                    .set(TYPE, type(m.type()))
                    .set(CA_NUMBER, m.caNumber())
                    .set(CA_MANUAL, SheetValues.yesNoText(caManual(m)))
                    .set(CA_VALID_UNTIL, SheetValues.brDate(m.caValidUntil()))
                    .set(CA_MANUFACTURER, m.caManufacturer())
                    .set(REPLACEMENT_DAYS, SheetValues.code(m.replacementDays()))
                    .set(UNIT_PRICE, m.unitPrice())
                    .set(MINIMUM_STOCK, SheetValues.code(m.minimumStock()))
                    .set(MAX_REQUEST, SheetValues.code(m.maxRequest()))
                    .set(CONTROLS_STOCK, SheetValues.yesNoText(m.controlsStock()))
                    .set(ACTIVE, SheetValues.yesNoText(m.active())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(SheetLists.ppeMaterials(s, x), MaterialDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, CODE, DESCRIPTION);
        MaterialDTO current = SheetValues.find(
                SheetLists.ppeMaterials(s, x), m -> norm(m.code()).equals(norm(r.text(CODE))));
        MaterialSaveDTO body = s.bridge().valid(body(r, current));
        if (current == null) {
            s.bridge().save(SheetRoutes.POST, SheetRoutes.PPE_MATERIALS, body, () -> s.ppe()
                    .createMaterial(body));
            x.forget(SheetLists.PPE_MATERIALS);
            return Saved.CREATED;
        }
        int id = current.id();
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.PPE_MATERIALS, id), body, () -> s.ppe()
                .updateMaterial(id, body));
        return Saved.UPDATED;
    }

    /** the filled columns (read in the order of the columns) over the registered material */
    private static MaterialSaveDTO body(Row r, MaterialDTO c) {
        Boolean caManual =
                r.has(CA_MANUAL) ? SheetValues.yesNo(r.text(CA_MANUAL)) : get(c, PpeMaterialsSheet::caManual);
        String caValidUntil = r.has(CA_VALID_UNTIL)
                ? SheetValues.isoDate(r.text(CA_VALID_UNTIL), "Validade do CA")
                : get(c, MaterialDTO::caValidUntil);
        Double replacementDays = number(r, REPLACEMENT_DAYS);
        Double unitPrice = number(r, UNIT_PRICE);
        Double minimumStock = number(r, MINIMUM_STOCK);
        Double maxRequest = number(r, MAX_REQUEST);
        Boolean controlsStock =
                r.has(CONTROLS_STOCK) ? SheetValues.yesNo(r.text(CONTROLS_STOCK)) : get(c, MaterialDTO::controlsStock);
        Boolean active = r.has(ACTIVE) ? SheetValues.yesNo(r.text(ACTIVE)) : get(c, MaterialDTO::active);
        return new MaterialSaveDTO(
                r.textOr(CODE, get(c, MaterialDTO::code)),
                r.textOr(DESCRIPTION, get(c, MaterialDTO::description)),
                r.has(TYPE) ? PpeMaterialType.fromApi(r.text(TYPE)) : get(c, MaterialDTO::type),
                r.textOr(CA_NUMBER, get(c, MaterialDTO::caNumber)),
                caManual,
                caValidUntil,
                r.textOr(CA_MANUFACTURER, get(c, MaterialDTO::caManufacturer)),
                r.has(REPLACEMENT_DAYS) ? SheetValues.integer(replacementDays) : get(c, MaterialDTO::replacementDays),
                r.has(UNIT_PRICE) ? SheetValues.decimal(unitPrice) : get(c, MaterialDTO::unitPrice),
                r.has(MINIMUM_STOCK) ? SheetValues.integer(minimumStock) : get(c, MaterialDTO::minimumStock),
                r.has(MAX_REQUEST) ? SheetValues.integer(maxRequest) : get(c, MaterialDTO::maxRequest),
                controlsStock,
                active);
    }

    private static Double number(Row r, Column c) {
        return r.has(c) ? SheetValues.number(r.text(c), c.title()) : null;
    }
}

package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.ppe.JobTitleDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.ProfileDTO;
import com.projecterp.ponto.dtos.ppe.ProfileJobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialInputDTO;
import com.projecterp.ponto.dtos.ppe.ProfileSaveDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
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
import com.projecterp.ponto.utils.Roles;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PPE profiles by job title, one row per material of the profile; the job titles (codes separated by comma) may go only
 * in the first row. Importing makes the materials and job titles of the profile the ones of the sheet.
 */
public final class PpeProfilesSheet extends Sheet {
    private static final double DEFAULT_QUANTITY = 1.0;

    private static final Column CODE = required("Perfil (código)", "code", "texto", "SOLDADOR");
    private static final Column DESCRIPTION = required("Perfil (descrição)", "description", "", "SOLDADOR");
    private static final Column MATERIAL = optional("Material (código)", "material", "código do material", "LUVA01");
    private static final Column QUANTITY = optional("Quantidade", "quantity", "padrão 1", "1");
    private static final Column REPLACEMENT_DAYS = optional("Troca (dias)", "replacementDays", "", "90");
    private static final Column JOB_TITLES = optional("Cargos (códigos)", "jobTitles", "ex.: 10, 12", "10");
    private static final Column ACTIVE = optional("Ativo", "active", "Sim ou Não (vazio = Sim)", "Sim");

    private static final Key<List<ProfileDTO>> PROFILES = Key.of("ppeProfiles");
    private static final Key<List<JobTitleDTO>> JOB_TITLE_LIST = Key.of("ppeJobTitles");

    private final SheetServices s;

    public PpeProfilesSheet(SheetServices s) {
        super(
                "ppeProfiles",
                "EPI · Perfis por cargo",
                "Materiais e EPIs",
                "Chave: Código do perfil. Uma linha por material do perfil; os cargos (códigos separados por vírgula) podem ir só na primeira linha. Ao importar, os materiais e cargos do perfil passam a ser os da planilha.",
                List.of(CODE, DESCRIPTION, MATERIAL, QUANTITY, REPLACEMENT_DAYS, JOB_TITLES, ACTIVE));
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

    @Override
    public boolean grouped() {
        return true;
    }

    private List<ProfileDTO> all(Context x) {
        return x.memo(PROFILES, () -> s.ppe().profiles());
    }

    private List<JobTitleDTO> jobTitles(Context x) {
        return x.memo(JOB_TITLE_LIST, () -> s.ppe().jobTitles());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (ProfileDTO p : all(x)) {
            List<String> titles = new ArrayList<>();
            for (ProfileJobTitleDTO j : listOf(p.jobTitles()))
                titles.add(SheetValues.codeById(jobTitles(x), JobTitleDTO::id, JobTitleDTO::code, j.jobTitleId()));
            List<ProfileMaterialDTO> materials = listOf(p.materials());
            if (materials.isEmpty()) out.add(line(p, null, String.join(", ", titles), true, x));
            boolean first = true;
            for (ProfileMaterialDTO m : materials) {
                out.add(line(p, m, first ? String.join(", ", titles) : "", first, x));
                first = false;
            }
        }
        return out;
    }

    private static <T> List<T> listOf(List<T> list) {
        return list == null ? List.of() : list;
    }

    private Line line(ProfileDTO profile, ProfileMaterialDTO material, String titles, boolean first, Context x) {
        Line line = new Line().set(CODE, profile.code()).set(DESCRIPTION, profile.description());
        if (material != null)
            line.set(
                            MATERIAL,
                            SheetValues.codeById(
                                    SheetLists.ppeMaterials(s, x),
                                    MaterialDTO::id,
                                    MaterialDTO::code,
                                    material.materialId()))
                    .set(QUANTITY, code(material.quantity()))
                    .set(REPLACEMENT_DAYS, code(material.replacementDays()));
        return line.set(JOB_TITLES, titles).set(ACTIVE, first ? SheetValues.yesNoText(profile.active()) : "");
    }

    @Override
    public String keyOf(Row r) {
        return r.text(CODE);
    }

    @Override
    public Set<String> existing(Context x) {
        return SheetValues.keys(all(x), ProfileDTO::code);
    }

    @Override
    protected Saved save(Context x, Row r) {
        throw new IllegalStateException("profiles are saved by group");
    }

    /** the rows of each profile together: its materials and job titles become the ones of the sheet */
    @Override
    public List<Result> saveAll(Context x, List<Row> rows) {
        Map<String, List<Row>> groups = new LinkedHashMap<>();
        List<Result> out = new ArrayList<>();
        for (Row r : rows) {
            if (!r.has(CODE)) out.add(new Result(r.number(), "", Action.ERROR, "Preencha \"Perfil (código)\"."));
            else
                groups.computeIfAbsent(norm(r.text(CODE)), k -> new ArrayList<>())
                        .add(r);
        }
        for (List<Row> group : groups.values()) out.addAll(saveGroup(x, group));
        out.sort(Comparator.comparingInt(Result::row));
        return out;
    }

    private List<Result> saveGroup(Context x, List<Row> group) {
        String profileCode = group.get(0).text(CODE);
        List<Result> out = new ArrayList<>();
        try {
            ProfileDTO current = SheetValues.find(all(x), p -> norm(p.code()).equals(norm(profileCode)));
            ProfileSaveDTO body = s.bridge().valid(profile(x, group, profileCode, current));
            s.bridge().save(SheetRoutes.POST, SheetRoutes.PPE_PROFILES, body, () -> s.ppe()
                    .saveProfile(body));
            for (Row r : group)
                out.add(current == null ? Result.created(r, profileCode) : Result.updated(r, profileCode));
        } catch (RuntimeException e) {
            String message = message(e);
            for (Row r : group) out.add(new Result(r.number(), profileCode, Action.ERROR, message));
        }
        return out;
    }

    /** a material of a row: the id found by its code, the quantity (empty or zero = 1) and the replacement days */
    private record Item(int materialId, double quantity, Double replacementDays) {
        ProfileMaterialInputDTO input() {
            return new ProfileMaterialInputDTO(
                    materialId, SheetValues.integer(quantity), SheetValues.integer(replacementDays));
        }
    }

    /** the profile of the group: description and active of the first row that has them, materials, job titles */
    private ProfileSaveDTO profile(Context x, List<Row> group, String profileCode, ProfileDTO current) {
        String description = "";
        Boolean active = null;
        List<Integer> titleIds = new ArrayList<>();
        List<Item> items = new ArrayList<>();
        for (Row r : group) {
            if (description.isEmpty()) description = r.text(DESCRIPTION);
            if (active == null) active = SheetValues.yesNo(r.text(ACTIVE));
            if (r.has(JOB_TITLES))
                for (String title : r.text(JOB_TITLES).split("[,;\\s]+")) {
                    if (title.isEmpty()) continue;
                    Integer id = SheetValues.idByCode(jobTitles(x), JobTitleDTO::code, JobTitleDTO::id, title, "Cargo");
                    if (!titleIds.contains(id)) titleIds.add(id);
                }
            if (r.has(MATERIAL)) items.add(item(x, r));
        }
        if (description.isEmpty()) throw new SheetException("Preencha \"Perfil (descrição)\".");
        List<ProfileMaterialInputDTO> materials = new ArrayList<>();
        for (Item i : items) materials.add(i.input());
        return new ProfileSaveDTO(
                current == null ? null : current.id(),
                profileCode,
                description,
                !Boolean.FALSE.equals(active),
                materials,
                titleIds);
    }

    private Item item(Context x, Row r) {
        MaterialDTO m = SheetValues.find(
                SheetLists.ppeMaterials(s, x), mm -> norm(mm.code()).equals(norm(r.text(MATERIAL))));
        if (m == null)
            throw new SheetException(
                    "Linha " + r.number() + ": material " + r.text(MATERIAL) + " não está cadastrado.");
        Double quantity = SheetValues.number(r.text(QUANTITY), "Quantidade");
        return new Item(m.id(), quantity(quantity), SheetValues.number(r.text(REPLACEMENT_DAYS), "Troca (dias)"));
    }

    /** an empty or zero quantity is 1, as always */
    static double quantity(Double q) {
        return q == null || q == 0 ? DEFAULT_QUANTITY : q;
    }
}

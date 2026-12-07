package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.locations.FenceDTO;
import com.projecterp.ponto.dtos.locations.FenceSaveDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Geofence: the clocking places of each person. Key: badge + place name; one row per place of each person. */
public final class GeofencesSheet extends Sheet {
    private static final Column BADGE = required("Crachá", "badge", "da pessoa", "1001");
    private static final Column NAME = required("Nome do local", "name", "", "MATRIZ");
    private static final Column LAT = required("Latitude", "lat", "ex.: -21,2611", "-21,2611");
    private static final Column LNG = required("Longitude", "lng", "ex.: -48,4964", "-48,4964");
    private static final Column RADIUS = required("Raio (m)", "radius", "metros", "200");
    private static final Column ACTIVE = optional("Ativo", "active", "Sim ou Não (vazio = Sim)", "Sim");

    private final SheetServices s;

    public GeofencesSheet(SheetServices s) {
        super(
                "geofences",
                "Cerca virtual (locais por pessoa)",
                "Cadastros",
                "Chave: Crachá + Nome do local. Uma linha por local de cada pessoa.",
                List.of(BADGE, NAME, LAT, LNG, RADIUS, ACTIVE));
        this.s = s;
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PERSONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_PERSONS_WRITE;
    }

    @Override
    public boolean grouped() {
        return true; // the badge repeats: one row per place
    }

    /** the places of a person, read once (again after a save) */
    private static Key<List<FenceDTO>> fences(int personId) {
        return Key.of("fences-" + personId);
    }

    private List<FenceDTO> fencesOf(Context x, int personId) {
        return x.memo(
                fences(personId),
                () -> s.locations().geofence(personId, x.who()).fences());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (Map.Entry<String, Integer> e : SheetLists.peopleByBadge(s, x).entrySet())
            for (FenceDTO f : fencesOf(x, e.getValue()))
                out.add(new Line()
                        .set(BADGE, e.getKey())
                        .set(NAME, f.name())
                        .set(LAT, f.lat())
                        .set(LNG, f.lng())
                        .set(RADIUS, code(f.radius()))
                        .set(ACTIVE, SheetValues.yesNoText(f.active())));
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(BADGE) + " · " + r.text(NAME);
    }

    @Override
    public Set<String> existing(Context x) {
        return Set.of();
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, BADGE, NAME, LAT, LNG, RADIUS);
        Integer id = SheetLists.peopleByBadge(s, x).get(r.text(BADGE));
        if (id == null) throw new SheetException("Crachá " + r.text(BADGE) + " não está cadastrado.");
        int personId = id;
        FenceDTO current =
                SheetValues.find(fencesOf(x, personId), f -> norm(f.name()).equals(norm(r.text(NAME))));
        Double lat = SheetValues.number(r.text(LAT), "Latitude");
        Double lng = SheetValues.number(r.text(LNG), "Longitude");
        Double radius = SheetValues.number(r.text(RADIUS), "Raio");
        boolean active = !Boolean.FALSE.equals(SheetValues.yesNo(r.text(ACTIVE)));
        FenceSaveDTO body = s.bridge()
                .valid(new FenceSaveDTO(current == null ? null : current.id(), lat, lng, radius, r.text(NAME), active));
        s.bridge().save(SheetRoutes.POST, SheetRoutes.geofence(personId), body, () -> s.locations()
                .saveFence(personId, body, x.who()));
        x.forget(fences(personId));
        return current == null ? Saved.CREATED : Saved.UPDATED;
    }
}

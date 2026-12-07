package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.dtos.persons.LookupItemDTO;
import com.projecterp.ponto.dtos.persons.LookupsDTO;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.dtos.persons.PersonPageDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.services.persons.PersonsService;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Key;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The lists several sheets look codes up in, read once per export or import. */
public final class SheetLists {
    private SheetLists() {}

    private static final int PERSON_PAGE = 200;
    private static final int MAX_PERSON_PAGES = 500;

    public static final Key<List<ScheduleSummaryDTO>> SCHEDULES = Key.of("schedules");
    public static final Key<LookupsDTO> LOOKUPS = Key.of("lookups");
    public static final Key<Map<String, Integer>> PEOPLE = Key.of("people");
    public static final Key<List<MaterialDTO>> PPE_MATERIALS = Key.of("ppeMaterials");

    /** the schedules (schedules, rosters and persons sheets) */
    public static List<ScheduleSummaryDTO> schedules(SheetServices s, Context x) {
        return x.memo(SCHEDULES, () -> s.schedules().list());
    }

    /** a list of the person form (departments, costCenters, jobTitles, locations, companies): id, code, label */
    public static List<LookupItemDTO> lookup(SheetServices s, Context x, String list) {
        LookupsDTO all = x.memo(LOOKUPS, () -> s.lookups().lookups(x.who()));
        List<LookupItemDTO> items =
                switch (list) {
                    case "companies" -> all.companies();
                    case "departments" -> all.departments();
                    case "costCenters" -> all.costCenters();
                    case "jobTitles" -> all.jobTitles();
                    case "locations" -> all.locations();
                    default -> throw new IllegalArgumentException("no lookup list " + list);
                };
        return items == null ? List.of() : items;
    }

    /** badge -> person id of every person (active and dismissed) the caller reaches */
    public static Map<String, Integer> peopleByBadge(SheetServices s, Context x) {
        return x.memo(PEOPLE, () -> {
            Map<String, Integer> m = new LinkedHashMap<>();
            for (int page = 1; page < MAX_PERSON_PAGES; page++) {
                PersonPageDTO p = s.persons()
                        .list(new PersonsService.ListQuery(page, PERSON_PAGE, null, "all", null, null, "asc"), x.who());
                for (PersonListItemDTO it : p.items()) m.put(SheetValues.code(it.badge()), it.id());
                if (page >= p.pages()) break;
            }
            return m;
        });
    }

    /** the PPE materials, also the inactive ones (materials and profiles sheets) */
    public static List<MaterialDTO> ppeMaterials(SheetServices s, Context x) {
        return x.memo(PPE_MATERIALS, () -> s.ppe().materials(true));
    }
}

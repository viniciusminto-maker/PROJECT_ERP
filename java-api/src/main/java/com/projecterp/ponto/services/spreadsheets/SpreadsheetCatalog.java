package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.services.spreadsheets.sheets.CalendarsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.ClassHoursSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.CompaniesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.EventsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.GeofencesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.JustificationsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.LookupListSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.ParametersSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.PersonsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.PpeMaterialsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.PpeProfilesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.PpeReasonsSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.PpeWarehousesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.RostersSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.SchedulesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.TolerancesSheet;
import com.projecterp.ponto.services.spreadsheets.sheets.UsersSheet;
import java.util.List;
import org.springframework.stereotype.Component;

/** Every registration of Settings -> Spreadsheets, in the order of the screen. */
@Component
public class SpreadsheetCatalog {
    private final List<Sheet> sheets;

    public SpreadsheetCatalog(SheetServices s) {
        this.sheets = List.of(
                new CompaniesSheet(s),
                new LookupListSheet(s, "departments", "Departamentos"),
                new LookupListSheet(s, "costCenters", "Centros de custo"),
                new LookupListSheet(s, "jobTitles", "Cargos"),
                new LookupListSheet(s, "locations", "Localizações"),
                new TolerancesSheet(s, "lateTolerances", "Tolerâncias de atraso", "late"),
                new TolerancesSheet(s, "overtimeTolerances", "Tolerâncias de hora extra", "overtime"),
                new SchedulesSheet(s),
                new RostersSheet(s),
                new ParametersSheet(s),
                new EventsSheet(s),
                new JustificationsSheet(s, "punchJustifications", "Justificativas de marcação", "punch"),
                new JustificationsSheet(s, "allowanceJustifications", "Justificativas de abono", "allowance"),
                new CalendarsSheet(s),
                new ClassHoursSheet(s),
                new PersonsSheet(s),
                new GeofencesSheet(s),
                new PpeMaterialsSheet(s),
                new PpeWarehousesSheet(s),
                new PpeProfilesSheet(s),
                new PpeReasonsSheet(s),
                new UsersSheet(s));
    }

    public List<Sheet> all() {
        return sheets;
    }

    /** the sheet with this key, or null */
    public Sheet find(String key) {
        for (Sheet sh : sheets) if (sh.key().equals(key)) return sh;
        return null;
    }
}

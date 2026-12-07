package com.projecterp.ponto.services.spreadsheets;

import static com.projecterp.ponto.services.spreadsheets.SheetHarness.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dtos.auth.TenantInfo;
import com.projecterp.ponto.dtos.calendars.CalendarDTO;
import com.projecterp.ponto.dtos.calendars.CalendarDetailDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.dtos.calendars.HolidayDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourDTO;
import com.projecterp.ponto.dtos.events.EventDetailDTO;
import com.projecterp.ponto.dtos.events.EventItemDTO;
import com.projecterp.ponto.dtos.events.EventListDTO;
import com.projecterp.ponto.dtos.events.SummaryDTO;
import com.projecterp.ponto.dtos.locations.FenceDTO;
import com.projecterp.ponto.dtos.locations.PersonGeofenceDTO;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.JustificationSavedDTO;
import com.projecterp.ponto.dtos.persons.LookupItemDTO;
import com.projecterp.ponto.dtos.persons.LookupsDTO;
import com.projecterp.ponto.dtos.persons.PersonDetailDTO;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.dtos.persons.PersonPageDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDayDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSummaryDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceDTO;
import com.projecterp.ponto.dtos.ppe.JobTitleDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.ProfileDTO;
import com.projecterp.ponto.dtos.ppe.ProfileJobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialDTO;
import com.projecterp.ponto.dtos.ppe.ReasonDTO;
import com.projecterp.ponto.dtos.ppe.SupportDTO;
import com.projecterp.ponto.dtos.ppe.WarehouseDTO;
import com.projecterp.ponto.dtos.registrations.CompanyDTO;
import com.projecterp.ponto.dtos.registrations.EventDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSummaryDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDayDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterDTO;
import com.projecterp.ponto.dtos.registrations.SimplePercentagesDTO;
import com.projecterp.ponto.dtos.users.UserDTO;
import com.projecterp.ponto.dtos.users.UsersPageDTO;
import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.enums.SuggestionKind;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.services.personsextra.TolerancesService;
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
import jakarta.validation.Validator;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

/*
 * Characterization of every sheet: the cells it exports for given records, and the DTOs (and change log routes) an import
 * of given rows sends to the services, with the messages of each row. The expected text of each sheet is in
 * src/test/resources/spreadsheets/parity/<sheet>.txt, recorded from the import that converted the DTOs through Jackson
 * (before the typed rows); -Dsheets.record=true writes the files again.
 */
@SpringBootTest(classes = ValidationAutoConfiguration.class)
class SheetParityTest {
    private static final Path GOLDEN = Path.of("src/test/resources/spreadsheets/parity");

    @Autowired
    Validator validator;

    SheetHarness h;

    @BeforeEach
    void setUp() {
        h = new SheetHarness(validator);
    }

    private void check(String name, String actual) throws IOException {
        Path file = GOLDEN.resolve(name + ".txt");
        if (Boolean.getBoolean("sheets.record")) {
            Files.createDirectories(GOLDEN);
            Files.writeString(file, actual, StandardCharsets.UTF_8);
        }
        assertEquals(Files.readString(file, StandardCharsets.UTF_8).replace("\r\n", "\n"), actual, name);
    }

    private static String repeat(int n) {
        return "X".repeat(n);
    }

    /* ---------------- companies ---------------- */

    private static CompanyDTO company(Long activeEmployees) {
        return new CompanyDTO(
                5,
                1,
                "EMPRESA UM",
                "UM",
                "CNPJ",
                "12.345.678/0001-95",
                null,
                "",
                null,
                "ISENTO",
                "15910-000",
                "RUA A",
                "100",
                null,
                "CENTRO",
                77,
                "MONTE ALTO",
                "SP",
                "1633334444",
                "MENSAGEM",
                LocalDate.of(2031, 1, 1),
                null,
                true,
                activeEmployees);
    }

    @Test
    void companies() throws IOException {
        when(h.companies.list(any())).thenReturn(List.of(company(3L)));
        when(h.companies.getById(eq(5), any())).thenReturn(company(null));
        check(
                "companies",
                h.run(
                        new CompaniesSheet(h.services),
                        row(
                                2,
                                "code",
                                "1",
                                "legalName",
                                "NOVA RAZAO",
                                "city",
                                "TAQUARITINGA",
                                "periodEnd",
                                "31/12/2031"),
                        row(3, "code", "1", "periodStart", "2031-02-03T10:00", "zipCode", "15910000"),
                        row(4, "code", "2", "legalName", "DOIS", "document", "123", "periodStart", "1/2/2031"),
                        row(5, "code", "abc", "legalName", "X"),
                        row(6, "code", "7", "periodStart", "31/02/2031"),
                        row(7, "code", "8", "legalName", repeat(1001)),
                        row(8, "code", "+10", "legalName", "MAIS"),
                        row(9, "code", "null", "legalName", "NULO"),
                        row(10, "code", "1.5"),
                        row(11, "code", "99999999999"),
                        row(12, "code", "012", "periodEnd", "2031-13-45"),
                        row(13, "legalName", "SEM CODIGO"),
                        row(14, "code", "15", "periodStart", "aa/bb")));
    }

    /* ---------------- persons ---------------- */

    private static PersonDetailDTO person1() {
        return new PersonDetailDTO(
                10,
                "MARIA",
                "1001",
                "1001",
                "12345678901",
                "1",
                "2",
                "3",
                "4",
                "100",
                "5",
                "6",
                "",
                "",
                "",
                "2031-02-01",
                new BigDecimal("2000.00"),
                0,
                220.0,
                "1990-05-04",
                "12345678909",
                "3",
                "F",
                "16",
                "33334444",
                "",
                "",
                "maria@x.com",
                true,
                false,
                false);
    }

    private static PersonDetailDTO person2() {
        return new PersonDetailDTO(
                11, "JOAO", "1002", "", "", "1", "2", "3", "4", "100", "5", "", "", "", "", "", null, 2, 7.33, "", "",
                "", "", "", "", "", "", "", false, false, true);
    }

    @Test
    void persons() throws IOException {
        when(h.persons.list(any(), any()))
                .thenReturn(new PersonPageDTO(
                        1,
                        200,
                        2,
                        1,
                        List.of(
                                new PersonListItemDTO(
                                        10, 1001L, "1001", "MARIA", "", "", "", "", null, false, null, false, false),
                                new PersonListItemDTO(
                                        11, 1002L, "", "JOAO", "", "", "", "", null, false, null, false, false))));
        when(h.persons.detail(eq(10), any())).thenReturn(person1());
        when(h.persons.detail(eq(11), any())).thenReturn(person2());
        when(h.persons.create(any(), any())).thenReturn(new PersonSaveResultDTO(99, null));
        when(h.schedules.list())
                .thenReturn(List.of(
                        new ScheduleSummaryDTO(3, 101, "COMERCIAL", "workday", "44:00", 0, ""),
                        new ScheduleSummaryDTO(4, 100, "OUTRO", "workday", "44:00", 0, "")));
        check(
                "persons",
                h.run(
                        new PersonsSheet(h.services),
                        row(
                                2,
                                "badge",
                                "1001",
                                "name",
                                "MARIA SOUZA",
                                "salary",
                                "1234,56",
                                "linkNumber",
                                "2,5",
                                "unhealthy",
                                "Não",
                                "category",
                                "hor",
                                "admissionDate",
                                "1/2/2031",
                                "scheduleCode",
                                "101",
                                "monthlyHours",
                                "220"),
                        row(3, "badge", "1002", "name", "JOAO SILVA"),
                        row(
                                4,
                                "badge",
                                "2000",
                                "name",
                                "NOVO",
                                "admissionDate",
                                "2031-03-01",
                                "companyCode",
                                "1",
                                "salary",
                                "1500.50",
                                "dualLink",
                                "Sim",
                                "linkNumber",
                                "x",
                                "hazardous",
                                "sim",
                                "category",
                                "3"),
                        row(5, "badge", "2001", "admissionDate", "01/01/2031"),
                        row(6, "badge", "2002", "name", "X", "admissionDate", "01/01/2031", "category", "x"),
                        row(7, "badge", "2003", "name", "X", "admissionDate", "01/01/2031", "dualLink", "talvez"),
                        row(8, "badge", "1001", "scheduleCode", "999"),
                        row(9, "badge", "1002", "scheduleCode", "100", "birthDate", "2031-13-01", "sex", "MASCULINO"),
                        row(10, "badge", "2004", "name", "Y", "admissionDate", "01/01/2031", "salary", "1e3"),
                        row(11, "badge", "2000", "name", "DE NOVO")));
    }

    /* ---------------- PPE materials ---------------- */

    private static MaterialDTO material(int id, String code, boolean caOfficial, String ca) {
        return new MaterialDTO(
                id,
                code,
                "DESCR " + code,
                id == 1 ? PpeMaterialType.PPE : PpeMaterialType.TOOL,
                ca,
                id == 1 ? "2031-01-02" : null,
                "",
                "FABR",
                "",
                id == 1 ? 90 : null,
                id == 1 ? new BigDecimal("12.50") : null,
                10,
                id == 1 ? null : 5,
                true,
                id == 1,
                false,
                "",
                0,
                Map.of(),
                0,
                caOfficial,
                false,
                null);
    }

    @Test
    void ppeMaterials() throws IOException {
        when(h.ppe.materials(true))
                .thenReturn(List.of(material(1, "LUVA01", false, "12345"), material(2, "BOTA", true, "999")));
        check(
                "ppeMaterials",
                h.run(
                        new PpeMaterialsSheet(h.services),
                        row(
                                2,
                                "code",
                                "luva01",
                                "description",
                                "LUVA NOVA",
                                "unitPrice",
                                "13,75",
                                "active",
                                "Não",
                                "type",
                                "uniforme",
                                "replacementDays",
                                "90.5"),
                        row(
                                3,
                                "code",
                                "CAPA",
                                "description",
                                "CAPA",
                                "type",
                                "UNIFORME",
                                "caValidUntil",
                                "01/02/2031",
                                "controlsStock",
                                "Sim",
                                "maxRequest",
                                "1.234,5",
                                "unitPrice",
                                "0,1"),
                        row(4, "code", "SEMDESC"),
                        row(5, "code", "X1", "description", "X", "minimumStock", "abc"),
                        row(6, "code", "BOTA", "description", "BOTA", "caManual", "Sim", "type", "TOOL"),
                        row(7, "code", "X2", "description", "X", "caNumber", repeat(41)),
                        row(8, "code", "X3", "description", "X", "replacementDays", "3000000000"),
                        row(9, "code", "X4", "description", "X", "caValidUntil", "2031-02-30"),
                        row(10, "code", "X5", "description", "X", "unitPrice", "NaN"),
                        row(11, "code", "X6", "description", "X", "unitPrice", "1e400"),
                        row(12, "code", "X7", "description", "X", "unitPrice", "1,5E3")));
    }

    /* ---------------- events ---------------- */

    @Test
    void events() throws IOException {
        when(h.events.list())
                .thenReturn(new EventListDTO(
                        List.of(),
                        List.of(
                                new EventItemDTO(
                                        1, 500, "HE 60", new BigDecimal("1.60"), "DE", "+", 70, "", false, false),
                                new EventItemDTO(2, 600, "FALTA", null, null, "-", null, "", false, false))));
        when(h.events.get(1))
                .thenReturn(new EventDetailDTO(
                        1,
                        500,
                        "HE 60",
                        new BigDecimal("1.60"),
                        true,
                        false,
                        true,
                        false,
                        true,
                        "HE",
                        false,
                        true,
                        false,
                        "DE",
                        7,
                        SuggestionKind.SURPLUS,
                        InconsistencyKind.NONE));
        when(h.events.get(2))
                .thenReturn(new EventDetailDTO(
                        2,
                        600,
                        "FALTA",
                        null,
                        false,
                        false,
                        false,
                        false,
                        false,
                        null,
                        false,
                        false,
                        false,
                        null,
                        null,
                        SuggestionKind.ABSENCE,
                        InconsistencyKind.ABSENCE));
        when(h.events.summaries())
                .thenReturn(
                        List.of(new SummaryDTO(7, 70, "R70", true, false), new SummaryDTO(8, 80, "R80", true, true)));
        check(
                "events",
                h.run(
                        new EventsSheet(h.services),
                        row(2, "code", "500", "description", "HE 50", "factor", "1,5", "summary", "80", "web", "Sim"),
                        row(
                                3,
                                "code",
                                "501",
                                "description",
                                "NOVO",
                                "category",
                                "dn",
                                "mirror",
                                "Sim",
                                "mirrorText",
                                "TXT"),
                        row(4, "code", "abc", "description", "X"),
                        row(5, "code", "502", "description", "X", "summary", "99"),
                        row(6, "code", "500.7", "description", "X"),
                        row(7, "code", "600", "description", "FALTA 2", "factor", "x"),
                        row(8, "code", "503", "description", "X", "category", "ABC"),
                        row(9, "code", "1e12", "description", "X"),
                        row(10, "code", "NaN", "description", "X"),
                        row(11, "code", "Infinity", "description", "X"),
                        row(12, "code", "-5,9", "description", "X")));
    }

    /* ---------------- lookups ---------------- */

    @Test
    void lookups() throws IOException {
        List<LookupItemDTO> departments = List.of(
                new LookupItemDTO(1, "10", "10 - VENDAS"),
                new LookupItemDTO(2, "011", "COMPRAS"),
                new LookupItemDTO(3, "12", null));
        when(h.lookups.lookups(any()))
                .thenReturn(new LookupsDTO(
                        List.of(new LookupItemDTO(9, "1", "1 - EMPRESA")),
                        departments,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of()));
        check(
                "lookups",
                h.run(
                        new LookupListSheet(h.services, "departments", "Departamentos"),
                        row(2, "code", "10", "description", "VENDAS"),
                        row(3, "code", "20", "description", "NOVO"),
                        row(4, "code", "2x", "description", "X"),
                        row(5, "code", "21.9", "description", repeat(1001)),
                        row(6, "code", "22")));
    }

    /* ---------------- tolerances ---------------- */

    @Test
    void tolerances() throws IOException {
        when(h.tolerances.list(TolerancesService.type("late")))
                .thenReturn(List.of(new ToleranceDTO(4, 1, "10 MIN", 10, true, null, false, 5, false, 10, true)));
        check(
                "tolerances",
                h.run(
                        new TolerancesSheet(h.services, "lateTolerances", "Tolerâncias de atraso", "late"),
                        row(2, "code", "1", "description", "DEZ", "breakMinutes", "7,5", "exitDeduct", "Sim"),
                        row(3, "code", "2", "description", "NOVA", "dailyMinutes", "300"),
                        row(4, "code", "3", "description", "X", "entryDeduct", "talvez"),
                        row(5, "code", "0", "description", "X"),
                        row(6, "code", "1", "description", "X", "breakMinutes", "-0,5"),
                        row(7, "code", "1", "description", "X", "breakMinutes", "NaN"),
                        row(8, "code", "1", "description", "X", "entryMinutes", "-Infinity")));
    }

    /* ---------------- schedules ---------------- */

    private static ScheduleDayDTO day(int i, String type, String start) {
        return new ScheduleDayDTO(
                i,
                "D" + i,
                type,
                "08:00",
                "00:00",
                false,
                true,
                false,
                null,
                start,
                0,
                start == null ? null : "12:00",
                0,
                start == null ? null : "13:00",
                0,
                start == null ? null : "17:00",
                0,
                "",
                null,
                null,
                null,
                null,
                null,
                "10:00",
                0,
                "10:15",
                0,
                null,
                null,
                null,
                null);
    }

    @Test
    void schedules() throws IOException {
        when(h.schedules.list())
                .thenReturn(List.of(new ScheduleSummaryDTO(3, 101, "COMERCIAL", "workday", "44:00", 0, "")));
        List<ScheduleDayDTO> days = new ArrayList<>();
        days.add(day(0, "weeklyRest", null));
        for (int i = 1; i <= 5; i++) days.add(day(i, "workday", "08:00"));
        days.add(day(6, "free", null));
        when(h.schedules.getById(3))
                .thenReturn(new ScheduleDTO(3, 101, "COMERCIAL", "workday", "44:00", "00:15", null, true, null, days));
        check(
                "schedules",
                h.run(
                        new SchedulesSheet(h.services),
                        row(
                                2,
                                "code",
                                "101",
                                "description",
                                "COMERCIAL 2",
                                "day1Start",
                                "07:00",
                                "day6Type",
                                "Jornada",
                                "day6Start",
                                "08:00",
                                "day2Type",
                                "dsr",
                                "day3Type",
                                "folga",
                                "day0Start",
                                "09:00"),
                        row(
                                3,
                                "code",
                                "102",
                                "description",
                                "NOVO",
                                "type",
                                "Britânico",
                                "weeklyHours",
                                "40:00",
                                "day1Start",
                                "08:00",
                                "day1End",
                                "17:00",
                                "day2Type",
                                "Compensado",
                                "day2Start",
                                "08:00"),
                        row(4, "code", "103", "description", "SEM TIPO"),
                        row(5, "code", "104", "description", "X", "type", "outro"),
                        row(6, "code", "101", "description", "SO DESC", "weeklyHours", "30:00")));
    }

    /* ---------------- rosters ---------------- */

    @Test
    void rosters() throws IOException {
        when(h.rosters.list()).thenReturn(List.of(new RosterSummaryDTO(8, 1, "12X36", "2031-01-01", 1, 1, 0)));
        when(h.rosters.getById(8))
                .thenReturn(new RosterDTO(
                        8,
                        1,
                        "12X36",
                        "2031-01-01",
                        12,
                        true,
                        false,
                        true,
                        false,
                        false,
                        true,
                        false,
                        false,
                        List.of(new RosterDayDTO(1, 3, "T", 101, "COM"), new RosterDayDTO(2, null, "F", null, null))));
        when(h.schedules.list())
                .thenReturn(List.of(new ScheduleSummaryDTO(3, 101, "COMERCIAL", "workday", "44:00", 0, "")));
        check(
                "rosters",
                h.run(
                        new RostersSheet(h.services),
                        row(2, "code", "1", "description", "12X36 B", "baseHours", "7,5"),
                        row(
                                3,
                                "code",
                                "1",
                                "description",
                                "12X36 C",
                                "sequence",
                                "t101, f d T-101",
                                "start",
                                "2031-02-01"),
                        row(4, "code", "2", "description", "NOVA", "start", "01/03/2031", "sequence", "T101 F"),
                        row(5, "code", "3", "description", "SEM INICIO", "sequence", "T101"),
                        row(6, "code", "4", "description", "X", "start", "01/03/2031"),
                        row(7, "code", "5", "description", "X", "start", "01/03/2031", "sequence", "T999"),
                        row(8, "code", "6", "description", "X", "start", "01/03/2031", "sequence", "TX"),
                        row(
                                9,
                                "code",
                                "7",
                                "description",
                                "X",
                                "start",
                                "01/03/2031",
                                "sequence",
                                "F",
                                "baseHours",
                                "Infinity")));
    }

    /* ---------------- parameters ---------------- */

    @Test
    void parameters() throws IOException {
        when(h.parameters.list())
                .thenReturn(List.of(
                        new ParameterSummaryDTO(1, 1, "BANCO", 0),
                        new ParameterSummaryDTO(2, 2, "EXTRA", 0),
                        new ParameterSummaryDTO(3, 3, "COMP", 0),
                        new ParameterSummaryDTO(4, 4, "OUTRO", 0),
                        new ParameterSummaryDTO(5, 5, "QUEBRADO", 0)));
        when(h.simpleParameters.get(1))
                .thenReturn(new SimpleParameterDTO(
                        1,
                        1,
                        "BANCO",
                        0,
                        "bank",
                        "",
                        new SimplePercentagesDTO("50", "60", "100"),
                        "bank100",
                        "pay100"));
        when(h.simpleParameters.get(2))
                .thenReturn(new SimpleParameterDTO(
                        2, 2, "EXTRA", 0, "overtime", "", new SimplePercentagesDTO("55.5", null, "100"), "x", "y"));
        when(h.simpleParameters.get(3))
                .thenReturn(new SimpleParameterDTO(3, 3, "COMP", 0, "compensation", "", null, "bank", "compensation"));
        when(h.simpleParameters.get(4))
                .thenReturn(new SimpleParameterDTO(4, 4, "OUTRO", 0, "other", "", null, null, null));
        when(h.simpleParameters.get(5)).thenThrow(new BusinessException("não lê"));
        check(
                "parameters",
                h.run(
                        new ParametersSheet(h.services),
                        row(2, "code", "1", "description", "BANCO", "mode", "Banco de horas"),
                        row(
                                3,
                                "code",
                                "10",
                                "description",
                                "NOVO",
                                "mode",
                                "Hora extra",
                                "weekdaysPercent",
                                "0",
                                "saturdayPercent",
                                "75,5",
                                "weeklyRestBank",
                                "bh11"),
                        row(4, "code", "11", "description", "X", "mode", "comp", "weeklyRestCompensation", "outra"),
                        row(5, "code", "12", "description", "X", "mode", "nada", "weeklyRestBank", "x"),
                        row(6, "code", "13", "description", "X", "mode", "banco", "sundayPercent", "abc"),
                        row(7, "code", "x", "description", "X", "mode", "banco")));
    }

    /* ---------------- justifications ---------------- */

    @Test
    void justifications() throws IOException {
        when(h.lookups.justifications("punch"))
                .thenReturn(List.of(new JustificationDTO(1, 1, "ESQUECEU"), new JustificationDTO(2, null, "OUTRA")));
        when(h.lookups.createJustification(eq("punch"), any(), any()))
                .thenAnswer(i -> new JustificationSavedDTO(
                        3,
                        3,
                        "X",
                        ((com.projecterp.ponto.dtos.persons.JustificationSaveDTO) i.getArgument(1))
                                .description()
                                .equals("ESQUECEU"),
                        null));
        check(
                "justifications",
                h.run(
                        new JustificationsSheet(
                                h.services, "punchJustifications", "Justificativas de marcação", "punch"),
                        row(2, "description", "ESQUECEU"),
                        row(3, "description", "NOVA", "code", "77"),
                        row(4, "code", "5"),
                        row(5, "description", repeat(1001))));
    }

    /* ---------------- calendars ---------------- */

    @Test
    void calendars() throws IOException {
        when(h.calendars.list())
                .thenReturn(List.of(
                        new CalendarSummaryDTO(1, 1, "MONTE ALTO", 2, 0), new CalendarSummaryDTO(2, 2, "VAZIO", 0, 0)));
        when(h.calendars.getById(1))
                .thenReturn(new CalendarDetailDTO(
                        new CalendarDTO(1, 1, "MONTE ALTO"),
                        List.of(
                                new HolidayDTO("2000-12-25", true, "N", "NATAL", false),
                                new HolidayDTO("2031-04-18", false, "N", "SEXTA SANTA", true))));
        when(h.calendars.getById(2)).thenReturn(new CalendarDetailDTO(new CalendarDTO(2, 2, "VAZIO"), List.of()));
        check(
                "calendars",
                h.run(
                        new CalendarsSheet(h.services),
                        row(
                                2,
                                "calendar",
                                "monte alto",
                                "date",
                                "25/12/2031",
                                "description",
                                "NATAL",
                                "repeatsYearly",
                                "Sim"),
                        row(
                                3,
                                "calendar",
                                "MONTE ALTO",
                                "date",
                                "2031-01-20",
                                "description",
                                "SAO SEBASTIAO",
                                "municipal",
                                "Sim"),
                        row(4, "calendar", "NOVO", "date", "01/01/2031", "description", "ANO NOVO"),
                        row(5, "calendar", "VAZIO"),
                        row(6, "date", "01/01/2031"),
                        row(7, "calendar", "RUIM", "date", "01/01/2031"),
                        row(8, "calendar", "RUIM", "date", "02/01/2031", "description", "X"),
                        row(9, "calendar", "OUTRO", "date", "x", "description", "X"),
                        row(
                                10,
                                "calendar",
                                "TALVEZ",
                                "date",
                                "01/01/2031",
                                "description",
                                "X",
                                "repeatsYearly",
                                "talvez")));
    }

    /* ---------------- class hours ---------------- */

    @Test
    void classHours() throws IOException {
        when(h.classHours.list())
                .thenReturn(List.of(new ClassHourDTO(
                        6,
                        1,
                        "1A AULA",
                        "07:00",
                        "07:50",
                        50,
                        5,
                        null,
                        75,
                        true,
                        false,
                        null,
                        new BigDecimal("1.50"),
                        21,
                        22,
                        23,
                        null,
                        2)));
        when(h.registrationLookups.events())
                .thenReturn(List.of(
                        new EventDTO(21, 100, "DADA", null),
                        new EventDTO(22, 101, "NAO DADA", null),
                        new EventDTO(23, 102, "FALTA", null),
                        new EventDTO(24, 103, "PREMIO", new BigDecimal("2"))));
        check(
                "classHours",
                h.run(
                        new ClassHoursSheet(h.services),
                        row(
                                2,
                                "code",
                                "1",
                                "description",
                                "1A AULA B",
                                "minutes",
                                "45,5",
                                "bonus",
                                "Sim",
                                "bonusEvent",
                                "103",
                                "bonusFactor",
                                "0,1"),
                        row(
                                3,
                                "code",
                                "2",
                                "description",
                                "NOVA",
                                "start",
                                "08:00",
                                "end",
                                "08:50",
                                "minutes",
                                "50",
                                "givenEvent",
                                "100",
                                "notGivenEvent",
                                "101",
                                "absenceEvent",
                                "102"),
                        row(4, "code", "3", "description", "X", "givenEvent", "999"),
                        row(5, "code", "4", "description", "X", "lateTolerance", "abc"),
                        row(6, "code", "x5", "description", "X")));
    }

    /* ---------------- geofences ---------------- */

    @Test
    void geofences() throws IOException {
        when(h.persons.list(any(), any()))
                .thenReturn(new PersonPageDTO(
                        1,
                        200,
                        1,
                        1,
                        List.of(new PersonListItemDTO(
                                10, 1001L, "1001", "MARIA", "", "", "", "", null, false, null, false, false))));
        when(h.locations.geofence(eq(10), any()))
                .thenReturn(new PersonGeofenceDTO(
                        List.of(
                                new FenceDTO(31, -21.2611, -48.4964, 200L, "MATRIZ", true),
                                new FenceDTO(32, -21.0, -48.0, null, "FILIAL", null)),
                        null,
                        null));
        check(
                "geofences",
                h.run(
                        new GeofencesSheet(h.services),
                        row(
                                2, "badge", "1001", "name", "matriz", "lat", "-21,5", "lng", "-48,25", "radius", "150",
                                "active", "Não"),
                        row(3, "badge", "1001", "name", "NOVA", "lat", "-21.1", "lng", "-48.1", "radius", "100,5"),
                        row(4, "badge", "9999", "name", "X", "lat", "1", "lng", "1", "radius", "1"),
                        row(5, "badge", "1001", "name", "X", "lat", "abc", "lng", "1", "radius", "1"),
                        row(6, "badge", "1001", "name", "X"),
                        row(7, "badge", "1001", "name", "Y", "lat", "NaN", "lng", "1", "radius", "Infinity")));
    }

    /* ---------------- PPE warehouses, profiles, reasons ---------------- */

    private static SupportDTO support() {
        return new SupportDTO(
                List.of(new WarehouseDTO("1", "CENTRAL", true), new WarehouseDTO("02", "FILIAL", false)),
                List.of(
                        new ReasonDTO(1, "1", "ENTREGA", 0, false, true),
                        new ReasonDTO(2, "2.0", "DEVOLUCAO", 1, true, true),
                        new ReasonDTO(3, "3", "OUTRO", 9, false, false)),
                new PpeSettingsDTO("", "", "", "", 0, 0, false),
                null);
    }

    @Test
    void ppeWarehouses() throws IOException {
        when(h.ppe.support()).thenReturn(support());
        check(
                "ppeWarehouses",
                h.run(
                        new PpeWarehousesSheet(h.services),
                        row(2, "code", "1", "description", "CENTRAL 2", "active", "Não"),
                        row(3, "code", "3", "description", "NOVO"),
                        row(4, "code", "4"),
                        row(5, "code", "5", "description", "X", "active", "x")));
    }

    @Test
    void ppeReasons() throws IOException {
        when(h.ppe.support()).thenReturn(support());
        check("ppeReasons", h.run(new PpeReasonsSheet(h.services)));
    }

    @Test
    void ppeProfiles() throws IOException {
        when(h.ppe.materials(true))
                .thenReturn(List.of(material(1, "LUVA01", false, "12345"), material(2, "BOTA", true, "999")));
        when(h.ppe.jobTitles())
                .thenReturn(List.of(
                        new JobTitleDTO(40, 10, "SOLDADOR", 0, ""), new JobTitleDTO(41, 12, "AJUDANTE", 0, "")));
        when(h.ppe.profiles())
                .thenReturn(List.of(
                        new ProfileDTO(
                                50,
                                "SOLD",
                                "SOLDADOR",
                                true,
                                List.of(
                                        new ProfileMaterialDTO(50, 1, 2, 90, "", ""),
                                        new ProfileMaterialDTO(50, 2, 1, null, "", "")),
                                List.of(new ProfileJobTitleDTO(50, 40, ""), new ProfileJobTitleDTO(50, 41, ""))),
                        new ProfileDTO(51, "VAZIO", "SEM MATERIAL", false, List.of(), List.of())));
        check(
                "ppeProfiles",
                h.run(
                        new PpeProfilesSheet(h.services),
                        row(
                                2,
                                "code",
                                "sold",
                                "description",
                                "SOLDADOR 2",
                                "material",
                                "luva01",
                                "quantity",
                                "0",
                                "jobTitles",
                                "10, 12;10"),
                        row(
                                3,
                                "code",
                                "SOLD",
                                "material",
                                "BOTA",
                                "quantity",
                                "2,5",
                                "replacementDays",
                                "30",
                                "active",
                                "Não"),
                        row(4, "code", "NOVO", "material", "LUVA01"),
                        row(5, "code", "NOVO", "description", "NOVO PERFIL"),
                        row(6, "description", "SEM CODIGO"),
                        row(7, "code", "RUIM", "description", "X", "material", "NADA"),
                        row(8, "code", "CARGO", "description", "X", "jobTitles", "99"),
                        row(9, "code", "QTD", "description", "X", "material", "BOTA", "quantity", "abc")));
    }

    /* ---------------- users ---------------- */

    @Test
    void users() throws IOException {
        when(h.lookups.lookups(any()))
                .thenReturn(new LookupsDTO(
                        List.of(new LookupItemDTO(9, "1", "1 - EMPRESA"), new LookupItemDTO(8, "2", "2 - OUTRA")),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of()));
        when(h.users.list(any()))
                .thenReturn(new UsersPageDTO(
                        List.of(
                                new UserDTO(
                                        1,
                                        "ana",
                                        "t",
                                        true,
                                        false,
                                        false,
                                        LocalDateTime.of(2031, 3, 4, 23, 30),
                                        null,
                                        List.of(9, 8, 7)),
                                new UserDTO(2, "bia", "outra", true, true, false, null, null, null),
                                new UserDTO(
                                        3,
                                        "caio",
                                        "t",
                                        false,
                                        true,
                                        true,
                                        LocalDateTime.of(1999, 1, 2, 0, 0),
                                        LocalDateTime.of(2031, 5, 6, 7, 8, 9),
                                        null)),
                        List.of(new TenantInfo("t", "T")),
                        true));
        check("users", h.run(new UsersSheet(h.services)));
    }
}

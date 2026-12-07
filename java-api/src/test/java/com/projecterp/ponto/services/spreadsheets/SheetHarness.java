package com.projecterp.ponto.services.spreadsheets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.calendars.CalendarsService;
import com.projecterp.ponto.services.classhours.ClassHoursService;
import com.projecterp.ponto.services.events.EventsService;
import com.projecterp.ponto.services.locations.LocationsService;
import com.projecterp.ponto.services.log.ChangeLogWriter;
import com.projecterp.ponto.services.persons.LookupsService;
import com.projecterp.ponto.services.persons.PersonsService;
import com.projecterp.ponto.services.personsextra.RostersService;
import com.projecterp.ponto.services.personsextra.TolerancesService;
import com.projecterp.ponto.services.personsextra.WorkdayService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.registrations.CompaniesService;
import com.projecterp.ponto.services.registrations.ParametersService;
import com.projecterp.ponto.services.registrations.RegistrationLookupsService;
import com.projecterp.ponto.services.registrations.SchedulesService;
import com.projecterp.ponto.services.registrations.SimpleParameterService;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Result;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.users.UsersService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.Roles;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.mockito.invocation.Invocation;

/*
 * Drives a sheet with every service mocked: what it exports (the cell texts of the file) and what an import sends to the
 * services and to the change log (every call, in order, with the DTOs as they are), for the characterization tests.
 */
final class SheetHarness {
    static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 1L, "rh", "t", "s", null, false, false, null, Set.of(), Roles.forPanelUser(false, false), "127.0.0.1");

    final CompaniesService companies = mock(CompaniesService.class, "companies");
    final LookupsService lookups = mock(LookupsService.class, "lookups");
    final TolerancesService tolerances = mock(TolerancesService.class, "tolerances");
    final SchedulesService schedules = mock(SchedulesService.class, "schedules");
    final RostersService rosters = mock(RostersService.class, "rosters");
    final ParametersService parameters = mock(ParametersService.class, "parameters");
    final SimpleParameterService simpleParameters = mock(SimpleParameterService.class, "simpleParameters");
    final EventsService events = mock(EventsService.class, "events");
    final RegistrationLookupsService registrationLookups =
            mock(RegistrationLookupsService.class, "registrationLookups");
    final CalendarsService calendars = mock(CalendarsService.class, "calendars");
    final ClassHoursService classHours = mock(ClassHoursService.class, "classHours");
    final PersonsService persons = mock(PersonsService.class, "persons");
    final WorkdayService workday = mock(WorkdayService.class, "workday");
    final LocationsService locations = mock(LocationsService.class, "locations");
    final PpeAdminService ppe = mock(PpeAdminService.class, "ppe");
    final UsersService users = mock(UsersService.class, "users");
    final ChangeLogWriter changeLog = mock(ChangeLogWriter.class, "changeLog");
    final SheetServices services;

    SheetHarness(Validator validator) {
        when(changeLog.around(any(), any(), any(), any())).thenAnswer(i -> ((Supplier<?>) i.getArgument(3)).get());
        services = new SheetServices(
                new SheetBridge(validator, changeLog),
                companies,
                lookups,
                tolerances,
                schedules,
                rosters,
                parameters,
                simpleParameters,
                events,
                registrationLookups,
                calendars,
                classHours,
                persons,
                workday,
                locations,
                ppe,
                users);
    }

    private Object[] mocks() {
        return new Object[] {
            companies,
            lookups,
            tolerances,
            schedules,
            rosters,
            parameters,
            simpleParameters,
            events,
            registrationLookups,
            calendars,
            classHours,
            persons,
            workday,
            locations,
            ppe,
            users,
            changeLog
        };
    }

    static Row row(int number, String... fieldsAndValues) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < fieldsAndValues.length; i += 2) values.put(fieldsAndValues[i], fieldsAndValues[i + 1]);
        return new Row(number, values);
    }

    /** the columns, the export (cell texts as the file writes them) and the result of importing the rows */
    String run(Sheet sheet, Row... rows) {
        StringBuilder out = new StringBuilder();
        out.append("# columns\n");
        for (Column c : sheet.columns()) out.append(c).append('\n');
        out.append("# export\n");
        for (List<String> cells : cells(sheet, sheet.export(new Context(WHO))))
            out.append(String.join(" | ", cells)).append('\n');
        out.append(calls());
        if (sheet.imports() && rows.length > 0) {
            out.append("# existing\n").append(new java.util.TreeSet<>(sheet.existing(new Context(WHO))));
            out.append('\n').append(calls());
            out.append("# import\n");
            for (Result r : sheet.saveAll(new Context(WHO), List.of(rows)))
                out.append(r).append('\n');
            out.append(calls());
        }
        String today = DateUtils.today();
        String year = String.valueOf(DateUtils.todayDate().getYear());
        return out.toString().replace(today, "<today>").replace("/" + year, "/<year>");
    }

    /** the texts of the cells, as SpreadsheetFiles writes them */
    private static List<List<String>> cells(Sheet sheet, List<Line> rows) {
        List<List<String>> out = new ArrayList<>();
        for (Line line : rows) {
            List<String> cells = new ArrayList<>();
            for (Column c : sheet.columns()) cells.add(SpreadsheetFiles.cell(line.get(c)));
            out.add(cells);
        }
        return out;
    }

    private final Set<Invocation> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** the calls to the services and to the change log since the last time, in order */
    private String calls() {
        List<Invocation> all = new ArrayList<>();
        for (Object m : mocks()) for (Invocation i : mockingDetails(m).getInvocations()) if (seen.add(i)) all.add(i);
        all.sort(Comparator.comparingInt(Invocation::getSequenceNumber));
        StringBuilder out = new StringBuilder("# calls\n");
        for (Invocation i : all) {
            if (i.getMethod().getName().equals("toString")) continue;
            String args = Arrays.stream(i.getArguments())
                    .map(a ->
                            a instanceof CredentialsDTO ? "who" : a instanceof Supplier<?> ? "work" : String.valueOf(a))
                    .collect(Collectors.joining(", "));
            out.append(i.getMock())
                    .append('.')
                    .append(i.getMethod().getName())
                    .append('(')
                    .append(args)
                    .append(")\n");
        }
        return out.toString();
    }
}

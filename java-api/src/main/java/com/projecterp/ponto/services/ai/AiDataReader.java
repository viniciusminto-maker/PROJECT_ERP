package com.projecterp.ponto.services.ai;

import static com.projecterp.ponto.utils.Roles.ROLE_CALENDARS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_DOCUMENTS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PPE_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_ROUTINES_READ;

import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.calendars.CalendarsService;
import com.projecterp.ponto.services.classhours.ClassHoursService;
import com.projecterp.ponto.services.documents.DocumentsService;
import com.projecterp.ponto.services.events.EventsService;
import com.projecterp.ponto.services.persons.LookupsService;
import com.projecterp.ponto.services.personsextra.RostersService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.ppe.PpeCaller;
import com.projecterp.ponto.services.ppe.PpeQueryService;
import com.projecterp.ponto.services.registrations.CompaniesService;
import com.projecterp.ponto.services.registrations.ParametersService;
import com.projecterp.ponto.services.registrations.SchedulesService;
import com.projecterp.ponto.services.routines.AllowanceSchedulesService;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/*
 * The "consultar" tool of the Maya: the GET routes it may read, each answered by the SAME service its controller calls
 * (no HTTP inside the API), with the caller's credentials and the role the route asks. AiRoutePolicyTest checks that every
 * route here is a registered GET route inside the read policy.
 */
@Component
public class AiDataReader {
    /** a readable route: the role its endpoint asks and the service call */
    public record Source(String role, Function<CredentialsDTO, Object> read) {}

    private final Map<String, Source> sources = new LinkedHashMap<>();

    public AiDataReader(
            PpeQueryService ppeQueries,
            PpeAdminService ppeAdmin,
            CompaniesService companies,
            SchedulesService schedules,
            ParametersService parameters,
            RostersService rosters,
            CalendarsService calendars,
            ClassHoursService classHours,
            EventsService events,
            AllowanceSchedulesService allowanceSchedules,
            DocumentsService documents,
            LookupsService lookups) {
        sources.put("/api/ppe/stock", new Source(ROLE_PPE_READ, who -> ppeQueries.stock(null)));
        sources.put("/api/ppe/materials", new Source(ROLE_PPE_READ, who -> ppeAdmin.materials(false)));
        sources.put("/api/ppe/panel", new Source(ROLE_PPE_READ, who -> ppeQueries.panel(PpeCaller.of(who))));
        sources.put("/api/registrations/companies", new Source(ROLE_REGISTRATIONS_READ, who -> companies.list(who)));
        sources.put("/api/registrations/schedules", new Source(ROLE_REGISTRATIONS_READ, who -> schedules.list()));
        sources.put("/api/registrations/parameters", new Source(ROLE_REGISTRATIONS_READ, who -> parameters.list()));
        sources.put("/api/registrations/rosters", new Source(ROLE_REGISTRATIONS_READ, who -> rosters.list()));
        sources.put("/api/registrations/calendars", new Source(ROLE_CALENDARS_READ, who -> calendars.list()));
        sources.put("/api/registrations/classHours", new Source(ROLE_REGISTRATIONS_READ, who -> classHours.list()));
        sources.put("/api/registrations/eventRegistrations", new Source(ROLE_REGISTRATIONS_READ, who -> events.list()));
        sources.put(
                "/api/routines/allowanceSchedules", new Source(ROLE_ROUTINES_READ, who -> allowanceSchedules.list()));
        sources.put("/api/documents", new Source(ROLE_DOCUMENTS_READ, who -> documents.list(who)));
        sources.put("/api/lookups", new Source(ROLE_PERSONS_READ, who -> lookups.lookups(who)));
        sources.put("/api/justifications", new Source(ROLE_PERSONS_READ, who -> lookups.justifications("allowance")));
    }

    /** the routes the Maya reads */
    public Set<String> routes() {
        return sources.keySet();
    }

    /** the data of a route for this caller; null when the route is not readable by the Maya or by the caller */
    public Object read(String route, CredentialsDTO who) {
        Source s = sources.get(AiRoutePolicy.path(route));
        if (s == null || !who.roles().contains(s.role())) return null;
        return s.read().apply(who);
    }
}

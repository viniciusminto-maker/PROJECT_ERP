package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.services.calendars.CalendarsService;
import com.projecterp.ponto.services.classhours.ClassHoursService;
import com.projecterp.ponto.services.events.EventsService;
import com.projecterp.ponto.services.locations.LocationsService;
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
import com.projecterp.ponto.services.users.UsersService;
import org.springframework.stereotype.Component;

/** The services the sheets read and save through (the same ones the routes of each registration call). */
@Component
public record SheetServices(
        SheetBridge bridge,
        CompaniesService companies,
        LookupsService lookups,
        TolerancesService tolerances,
        SchedulesService schedules,
        RostersService rosters,
        ParametersService parameters,
        SimpleParameterService simpleParameters,
        EventsService events,
        RegistrationLookupsService registrationLookups,
        CalendarsService calendars,
        ClassHoursService classHours,
        PersonsService persons,
        WorkdayService workday,
        LocationsService locations,
        PpeAdminService ppe,
        UsersService users) {}

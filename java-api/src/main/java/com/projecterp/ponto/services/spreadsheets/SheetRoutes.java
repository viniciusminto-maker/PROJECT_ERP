package com.projecterp.ponto.services.spreadsheets;

import java.util.List;

/*
 * The route of each change a sheet makes, ONLY for the change log (module, action, the record compared field by field):
 * the sheets call the services directly, never these routes. SheetRoutesTest checks every one against the route table of
 * the API (the controller annotations), so a renamed route breaks the build instead of the log.
 */
public final class SheetRoutes {
    private SheetRoutes() {}

    public static final String POST = "POST";
    public static final String PUT = "PUT";

    public static final String COMPANIES = "/api/registrations/companies";
    public static final String SCHEDULES = "/api/registrations/schedules";
    public static final String ROSTERS = "/api/registrations/rosters";
    public static final String SIMPLE_PARAMETERS = "/api/registrations/parameters/simple";
    public static final String EVENTS = "/api/registrations/eventRegistrations";
    public static final String CALENDARS = "/api/registrations/calendars";
    public static final String CLASS_HOURS = "/api/registrations/classHours";
    public static final String PERSONS = "/api/persons";
    public static final String PPE_MATERIALS = "/api/ppe/materials";
    public static final String PPE_WAREHOUSE = "/api/ppe/warehouse";
    public static final String PPE_PROFILES = "/api/ppe/profiles";

    /** a record of a collection: /api/x/{id} */
    public static String record(String collection, Object id) {
        return collection + "/" + SheetValues.code(id);
    }

    public static String lookup(String type) {
        return "/api/lookups/" + type;
    }

    public static String tolerances(String type) {
        return "/api/registrations/tolerances/" + type;
    }

    public static String justifications(String type) {
        return "/api/justifications/" + type;
    }

    public static String workday(Object personId) {
        return record(PERSONS, personId) + "/workday";
    }

    public static String geofence(Object personId) {
        return record(PERSONS, personId) + "/geofence";
    }

    /** a sample of every route above (method, path), for SheetRoutesTest */
    public static final List<String[]> SAMPLES = List.of(
            new String[] {POST, COMPANIES},
            new String[] {PUT, record(COMPANIES, 1)},
            new String[] {POST, lookup("departments")},
            new String[] {POST, lookup("costCenters")},
            new String[] {POST, lookup("jobTitles")},
            new String[] {POST, lookup("locations")},
            new String[] {POST, tolerances("late")},
            new String[] {POST, tolerances("overtime")},
            new String[] {POST, SCHEDULES},
            new String[] {PUT, record(SCHEDULES, 1)},
            new String[] {POST, ROSTERS},
            new String[] {PUT, record(ROSTERS, 1)},
            new String[] {POST, SIMPLE_PARAMETERS},
            new String[] {POST, EVENTS},
            new String[] {PUT, record(EVENTS, 1)},
            new String[] {POST, justifications("punch")},
            new String[] {POST, justifications("allowance")},
            new String[] {POST, CALENDARS},
            new String[] {PUT, record(CALENDARS, 1)},
            new String[] {POST, CLASS_HOURS},
            new String[] {PUT, record(CLASS_HOURS, 1)},
            new String[] {POST, PERSONS},
            new String[] {PUT, record(PERSONS, 1)},
            new String[] {PUT, workday(1)},
            new String[] {POST, geofence(1)},
            new String[] {POST, PPE_MATERIALS},
            new String[] {PUT, record(PPE_MATERIALS, 1)},
            new String[] {POST, PPE_WAREHOUSE},
            new String[] {POST, PPE_PROFILES});
}

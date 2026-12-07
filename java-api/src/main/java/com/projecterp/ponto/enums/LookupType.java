package com.projecterp.ponto.enums;

import java.util.Arrays;
import java.util.Optional;

/**
 * The registration lists of the person form. {@code path} is the value in the route (POST /api/lookups/{type});
 * {@code creatable} = the person form may add an item (the others have their own screens).
 */
public enum LookupType {
    COMPANIES("companies", false),
    DEPARTMENTS("departments", true),
    COST_CENTERS("costCenters", true),
    JOB_TITLES("jobTitles", true),
    SCHEDULES("schedules", false),
    PARAMETERS("parameters", false),
    CALENDARS("calendars", true),
    LATE_TOLERANCES("lateTolerances", true),
    OVERTIME_TOLERANCES("overtimeTolerances", true),
    LOCATIONS("locations", true);

    private final String path;
    private final boolean creatable;

    LookupType(String path, boolean creatable) {
        this.path = path;
        this.creatable = creatable;
    }

    public String path() {
        return path;
    }

    public boolean creatable() {
        return creatable;
    }

    public static Optional<LookupType> fromPath(String value) {
        return Arrays.stream(values()).filter(t -> t.path.equals(value)).findFirst();
    }
}

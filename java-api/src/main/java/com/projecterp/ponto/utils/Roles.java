package com.projecterp.ponto.utils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/*
 * Authorities of the API, pattern ROLE_{DOMAIN}_{ACTION} (hub-api). They are DERIVED by the authentication filter from
 * what the legacy Auth already decides (security/SessionAuthenticationFilter): nothing new is stored in the database.
 *   - a panel user session (Bearer or cookie) that passed MFA and the password policy -> ROLE_USER + every domain role
 *     a panel user has today (all registrations, timesheet, reports... are open to any user of the tenant, the company
 *     scope narrows the data);
 *   - master -> + ROLE_MASTER; "gerir usuários" -> + ROLE_USERS_MANAGE;
 *   - a device (Authorization: Device ...) -> ROLE_DEVICE only; with a valid warehouse credential (X-Almox) -> ROLE_WAREHOUSE
 *     only (it reaches just the warehouse routes, as the legacy authMW did).
 * Every migrated endpoint has @Secured with these constants.
 */
public final class Roles {
    private Roles() {}

    /* special */
    public static final String ROLE_USER = "ROLE_USER";
    public static final String ROLE_MASTER = "ROLE_MASTER";
    public static final String ROLE_USERS_MANAGE = "ROLE_USERS_MANAGE";
    public static final String ROLE_DEVICE = "ROLE_DEVICE";
    public static final String ROLE_WAREHOUSE = "ROLE_WAREHOUSE";

    /* CALENDARS (holiday calendars, Registrations -> Calendars) */
    public static final String ROLE_CALENDARS_READ = "ROLE_CALENDARS_READ";
    public static final String ROLE_CALENDARS_WRITE = "ROLE_CALENDARS_WRITE";

    /* ACCESS (auth, users, devices, tenants, employee credential, people manager, dashboard) */
    /** Spring's anonymous authority: the public routes (login, refresh, logout, health, version) */
    public static final String ROLE_ANONYMOUS = "ROLE_ANONYMOUS";
    /** a master session without the authenticator while MFA_MASTER=1: only /api/auth/me and the MFA enrollment */
    public static final String ROLE_AUTH_MFA_PENDING = "ROLE_AUTH_MFA_PENDING";
    /** a session whose password expired or is temporary: only /api/auth/me, the MFA screens and changePassword */
    public static final String ROLE_AUTH_PASSWORD_PENDING = "ROLE_AUTH_PASSWORD_PENDING";

    public static final String ROLE_DEVICES_READ = "ROLE_DEVICES_READ";
    public static final String ROLE_WAREHOUSE_CREDENTIAL_ISSUE = "ROLE_WAREHOUSE_CREDENTIAL_ISSUE";
    public static final String ROLE_PEOPLE_MANAGER_READ = "ROLE_PEOPLE_MANAGER_READ";
    public static final String ROLE_PEOPLE_MANAGER_WRITE = "ROLE_PEOPLE_MANAGER_WRITE";
    public static final String ROLE_DASHBOARD_READ = "ROLE_DASHBOARD_READ";
    /* POINT AND WORKDAY (clocking, timesheet, closure, routines, fiscal, solicitations, reports, Saturno import) */
    public static final String ROLE_CLOCKING_READ = "ROLE_CLOCKING_READ";
    public static final String ROLE_CLOCKING_WRITE = "ROLE_CLOCKING_WRITE";
    public static final String ROLE_TIMESHEET_READ = "ROLE_TIMESHEET_READ";
    public static final String ROLE_TIMESHEET_WRITE = "ROLE_TIMESHEET_WRITE";
    public static final String ROLE_CLOSURE_READ = "ROLE_CLOSURE_READ";
    public static final String ROLE_CLOSURE_WRITE = "ROLE_CLOSURE_WRITE";
    public static final String ROLE_ROUTINES_READ = "ROLE_ROUTINES_READ";
    public static final String ROLE_ROUTINES_WRITE = "ROLE_ROUTINES_WRITE";
    public static final String ROLE_FISCAL_READ = "ROLE_FISCAL_READ";
    public static final String ROLE_FISCAL_WRITE = "ROLE_FISCAL_WRITE";
    public static final String ROLE_SOLICITATIONS_READ = "ROLE_SOLICITATIONS_READ";
    public static final String ROLE_SOLICITATIONS_WRITE = "ROLE_SOLICITATIONS_WRITE";
    public static final String ROLE_REPORTS_READ = "ROLE_REPORTS_READ";

    /* PERSONS AND REGISTRATIONS (ml-7 stage 2: persons, lookups, justifications, workday, situations, classes, messages,
     * geofence, companies, schedules, parameters, tolerances, rosters, class hours, events, locations, documents,
     * maintenance) */
    public static final String ROLE_PERSONS_READ = "ROLE_PERSONS_READ";
    public static final String ROLE_PERSONS_WRITE = "ROLE_PERSONS_WRITE";
    public static final String ROLE_REGISTRATIONS_READ = "ROLE_REGISTRATIONS_READ";
    public static final String ROLE_REGISTRATIONS_WRITE = "ROLE_REGISTRATIONS_WRITE";
    public static final String ROLE_LOCATIONS_READ = "ROLE_LOCATIONS_READ";
    public static final String ROLE_DOCUMENTS_READ = "ROLE_DOCUMENTS_READ";
    public static final String ROLE_DOCUMENTS_WRITE = "ROLE_DOCUMENTS_WRITE";
    public static final String ROLE_MAINTENANCE_READ = "ROLE_MAINTENANCE_READ";
    public static final String ROLE_MAINTENANCE_WRITE = "ROLE_MAINTENANCE_WRITE";
    /* PPE (materials and PPE: panel screens, the warehouse login inside the app and the employee/manager app) */
    public static final String ROLE_PPE_READ = "ROLE_PPE_READ";
    public static final String ROLE_PPE_WRITE = "ROLE_PPE_WRITE";
    public static final String ROLE_PPE_APP = "ROLE_PPE_APP";

    /** PPE roles of a panel user: every /api/ppe and /api/app/ppe route, as today */
    public static final List<String> PPE_PANEL_ROLES = List.of(ROLE_PPE_READ, ROLE_PPE_WRITE, ROLE_PPE_APP);

    // a device reaches the app routes with ROLE_DEVICE and the warehouse credential the warehouse routes with
    // ROLE_WAREHOUSE (both listed in the @Secured of those endpoints and limited by URL in SecurityConfiguration)

    /* NR1 (NR-1 key per company, readings, monitor; the index itself is master only, checked in the service) */
    public static final String ROLE_NR1_READ = "ROLE_NR1_READ";
    public static final String ROLE_NR1_WRITE = "ROLE_NR1_WRITE";
    /** Settings -> NR-1 of every tenant: the master user only */
    public static final String ROLE_NR1_MANAGE = "ROLE_NR1_MANAGE";

    /* SETTINGS (change log, system log, spreadsheets) and the Maya assistant */
    public static final String ROLE_LOG_READ = "ROLE_LOG_READ";
    public static final String ROLE_SPREADSHEETS_READ = "ROLE_SPREADSHEETS_READ";
    public static final String ROLE_SPREADSHEETS_WRITE = "ROLE_SPREADSHEETS_WRITE";
    public static final String ROLE_AI_USE = "ROLE_AI_USE";
    /** the Maya conversation audit: the master user only */
    public static final String ROLE_AI_AUDIT = "ROLE_AI_AUDIT";

    /** NR-1 roles of every panel user */
    public static final List<String> NR1_PANEL_ROLES = List.of(ROLE_NR1_READ, ROLE_NR1_WRITE);

    /** the domain roles every panel user has today (grows as modules are migrated) */
    public static final List<String> PANEL_USER_ROLES = List.of(
            ROLE_CALENDARS_READ,
            ROLE_CALENDARS_WRITE,
            // ACCESS
            ROLE_DEVICES_READ,
            ROLE_WAREHOUSE_CREDENTIAL_ISSUE,
            ROLE_PEOPLE_MANAGER_READ,
            ROLE_PEOPLE_MANAGER_WRITE,
            ROLE_DASHBOARD_READ,
            // point and workday
            ROLE_CLOCKING_READ,
            ROLE_CLOCKING_WRITE,
            ROLE_TIMESHEET_READ,
            ROLE_TIMESHEET_WRITE,
            ROLE_CLOSURE_READ,
            ROLE_CLOSURE_WRITE,
            ROLE_ROUTINES_READ,
            ROLE_ROUTINES_WRITE,
            ROLE_FISCAL_READ,
            ROLE_FISCAL_WRITE,
            ROLE_SOLICITATIONS_READ,
            ROLE_SOLICITATIONS_WRITE,
            ROLE_REPORTS_READ,
            // persons and registrations
            ROLE_PERSONS_READ,
            ROLE_PERSONS_WRITE,
            ROLE_REGISTRATIONS_READ,
            ROLE_REGISTRATIONS_WRITE,
            ROLE_LOCATIONS_READ,
            ROLE_DOCUMENTS_READ,
            ROLE_DOCUMENTS_WRITE,
            ROLE_MAINTENANCE_READ,
            ROLE_MAINTENANCE_WRITE,
            // settings and the Maya
            ROLE_LOG_READ,
            ROLE_SPREADSHEETS_READ,
            ROLE_SPREADSHEETS_WRITE,
            ROLE_AI_USE);

    /** the roles of a panel user session */
    public static Set<String> forPanelUser(boolean master, boolean manageUsers) {
        Set<String> roles = new LinkedHashSet<>();
        roles.add(ROLE_USER);
        roles.addAll(PANEL_USER_ROLES);
        /* PPE */
        roles.addAll(PPE_PANEL_ROLES);
        /* NR1 */
        roles.addAll(NR1_PANEL_ROLES);
        if (master) roles.add(ROLE_NR1_MANAGE);
        if (master) roles.add(ROLE_AI_AUDIT);
        if (master) roles.add(ROLE_MASTER);
        if (master || manageUsers) roles.add(ROLE_USERS_MANAGE);
        return roles;
    }

    /**
     * The roles of a device. The warehouse credential (X-Almox) is NOT a device for the device routes (the legacy authMW
     * only let it reach the warehouse routes): it has ROLE_WAREHOUSE only.
     */
    public static Set<String> forDevice(boolean warehouse) {
        return warehouse ? Set.of(ROLE_WAREHOUSE) : Set.of(ROLE_DEVICE);
    }

    /** a panel session that may only finish the MFA enrollment (master, MFA_MASTER=1) or change the password */
    public static Set<String> forPendingSession(boolean mfaPending) {
        return Set.of(mfaPending ? ROLE_AUTH_MFA_PENDING : ROLE_AUTH_PASSWORD_PENDING);
    }
}

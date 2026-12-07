package com.projecterp.ponto.services.ai;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/*
 * The only routes the Maya acts on, in one place. It never calls them: a read goes straight to the service
 * (AiDataReader) and a write is only PROPOSED, the browser runs it after the user confirms. Every route is checked against
 * the route table of the API (ApiRoutes, from the controller annotations); AiRoutePolicyTest compares the lists below
 * with the registered routes, so a renamed route breaks the build instead of a proposal.
 */
@Component
@RequiredArgsConstructor
public class AiRoutePolicy {
    /** what the Maya may read (prefixes of registered GET routes) */
    public static final List<String> READ_PREFIXES = List.of(
            "/api/persons",
            "/api/timesheet",
            "/api/ppe",
            "/api/routines/allowanceSchedules",
            "/api/registrations",
            "/api/dashboard",
            "/api/documents",
            "/api/lookups",
            "/api/justifications");

    /** what the Maya may propose to change (prefixes of registered POST/PUT routes) */
    public static final List<String> WRITE_PREFIXES = List.of(
            "/api/timesheet/",
            "/api/ppe/movements",
            "/api/ppe/stock/entry",
            "/api/ppe/inventory",
            "/api/ppe/materials",
            "/api/ppe/profiles",
            "/api/ppe/managers",
            "/api/routines/recalculate",
            "/api/routines/allowanceSchedules",
            "/api/registrations/calendars");

    /** never, even under an allowed prefix: access, tenants, cleanup, device sync, the app and the closure */
    public static final List<String> FORBIDDEN_PREFIXES = List.of(
            "/api/auth",
            "/api/users",
            "/api/devices",
            "/api/admin",
            "/api/routines/cleanup",
            "/api/sync",
            "/api/app/",
            "/api/closure/");

    private final ApiRoutes apiRoutes;

    /** a read the Maya may do: an allowed, not forbidden, registered GET route */
    public boolean readable(String route) {
        String path = path(route);
        return allowed(path, READ_PREFIXES) && apiRoutes.exists("GET", path);
    }

    /** a change the Maya may propose: POST or PUT on an allowed, not forbidden, registered route */
    public boolean writable(String method, String route) {
        String path = path(route);
        return (method.equals("POST") || method.equals("PUT"))
                && allowed(path, WRITE_PREFIXES)
                && apiRoutes.exists(method, path);
    }

    private static boolean allowed(String path, List<String> prefixes) {
        return prefixes.stream().anyMatch(p -> matches(path, p))
                && FORBIDDEN_PREFIXES.stream().noneMatch(p -> matches(path, p));
    }

    /** a prefix ending in "/" covers what is under it; otherwise the path itself or what is under it */
    static boolean matches(String path, String prefix) {
        if (prefix.endsWith("/")) return path.startsWith(prefix);
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }

    /** the route without its query string */
    static String path(String route) {
        int query = route.indexOf('?');
        return query >= 0 ? route.substring(0, query) : route;
    }
}

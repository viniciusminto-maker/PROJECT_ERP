package com.projecterp.ponto.components.http;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.services.ai.AiDataReader;
import com.projecterp.ponto.services.ai.AiRoutePolicy;
import com.projecterp.ponto.services.ai.ApiRoutes;
import com.projecterp.ponto.services.log.ChangeLogRules;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.tools.ControllerRoutes;
import java.lang.reflect.Constructor;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/*
 * Every route written somewhere outside its controller is checked against the single route table of the API (ControllerRoutes,
 * read from the controller annotations): the Maya's read/write policy and proposals, the routes the spreadsheets log
 * their changes under and the registrations the change log compares field by field. A renamed route breaks here.
 */
class RouteTablesTest {
    private static final ControllerRoutes ROUTES = ControllerRoutes.get();

    /** the Maya's view of the table (MvcApiRoutes needs the Spring context; ControllerRoutesTest proves they agree) */
    private static final ApiRoutes API = (method, path) -> {
        int q = path.indexOf('?');
        return ROUTES.find(method, q >= 0 ? path.substring(0, q) : path) != null;
    };

    private static boolean registered(String method, String path) {
        return ROUTES.find(method, path) != null;
    }

    private static boolean anyRoute(String method, String prefix) {
        return ROUTES.routes().stream()
                .filter(r -> r.method().equals(method))
                .anyMatch(r -> r.pattern().equals(prefix)
                        || r.pattern().startsWith(prefix.endsWith("/") ? prefix : prefix + "/"));
    }

    @Test
    void mayaReadPrefixesMatchRegisteredGetRoutes() {
        for (String p : AiRoutePolicy.READ_PREFIXES) assertTrue(anyRoute("GET", p), "no GET route under " + p);
    }

    @Test
    void mayaWritePrefixesMatchRegisteredWriteRoutes() {
        for (String p : AiRoutePolicy.WRITE_PREFIXES)
            assertTrue(anyRoute("POST", p) || anyRoute("PUT", p), "no POST/PUT route under " + p);
    }

    @Test
    void mayaForbiddenPrefixesStillExist() {
        for (String p : AiRoutePolicy.FORBIDDEN_PREFIXES)
            assertTrue(ROUTES.routes().stream().anyMatch(r -> r.pattern().startsWith(p)), "nothing under " + p);
    }

    @Test
    void mayaReadsOnlyRegisteredGetRoutesOfItsPolicy() throws Exception {
        AiRoutePolicy policy = new AiRoutePolicy(API);
        Constructor<?> c = AiDataReader.class.getConstructors()[0];
        Object[] nulls = new Object[c.getParameterCount()];
        AiDataReader reader = (AiDataReader) c.newInstance(nulls);
        for (String route : reader.routes()) {
            assertTrue(registered("GET", route), route + " is not a GET route");
            assertTrue(policy.readable(route), route + " is outside the read policy");
        }
    }

    @Test
    void mayaProposalsAreRegisteredRoutes() {
        AiRoutePolicy policy = new AiRoutePolicy(API);
        assertTrue(policy.writable("POST", "/api/ppe/movements/12/cancel"), "cancel movement");
        assertTrue(policy.writable("POST", "/api/routines/recalculate"), "recalculate");
        assertFalse(policy.writable("POST", "/api/users"), "users are forbidden");
        assertFalse(policy.writable("POST", "/api/closure/reopen"), "closure is forbidden");
        assertFalse(policy.writable("POST", "/api/clocking/punch"), "the old clocking punch route does not exist");
        assertFalse(policy.writable("DELETE", "/api/timesheet/onCall"), "only POST/PUT");
    }

    @Test
    void spreadsheetLogRoutesAreRegistered() {
        for (String[] r : SheetRoutes.SAMPLES) assertTrue(registered(r[0], r[1]), r[0] + " " + r[1]);
    }

    @Test
    void changeLogTrackedRoutesAreRegisteredEdits() {
        for (ChangeLogRules.TrackedRoute t : ChangeLogRules.TRACKED) {
            Pattern p = t.path();
            List<ControllerRoutes.Route> edits = ROUTES.routes().stream()
                    .filter(r -> r.method().equals("PUT") || r.method().equals("DELETE"))
                    .filter(r ->
                            p.matcher(r.pattern().replaceAll("\\{[^}]*}", "1")).find())
                    .toList();
            assertFalse(edits.isEmpty(), "no PUT/DELETE route for " + p);
            assertNotNull(t.table());
        }
    }
}

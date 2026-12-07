package com.projecterp.ponto.components.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.tools.ControllerRoutes;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/*
 * The route table the tools read without a Spring context (tools/ControllerRoutes: RouteLister of tools/teste, the
 * OpenAPI contract, RouteTablesTest) is exactly the one Spring registered (RequestMappingHandlerMapping, MvcApiRoutes),
 * and every route is under /api (the security chain covers /api and /api/** only).
 */
@SpringBootTest
class ControllerRoutesTest {
    @Autowired
    MvcApiRoutes apiRoutes;

    @Test
    void annotationTableIsSpringsTable() {
        Set<String> scanned = new TreeSet<>();
        for (ControllerRoutes.Route r : ControllerRoutes.get().routes()) scanned.add(r.method() + " " + r.pattern());
        Set<String> registered = new TreeSet<>();
        for (MvcApiRoutes.Route r : apiRoutes.routes())
            registered.add(r.method() + " " + r.pattern().getPatternString());
        assertEquals(scanned, registered);
        assertEquals(ControllerRoutes.get().routes().size(), apiRoutes.routes().size());
        for (String r : registered) assertTrue(r.contains(" /api/") || r.endsWith(" /api"), r);
    }

    @Test
    void mayaSeesTheRegisteredRoutes() {
        assertTrue(apiRoutes.exists("GET", "/api/registrations/calendars/12?x=1"));
        assertTrue(apiRoutes.exists("HEAD", "/api/registrations/calendars/12"));
        assertFalse(apiRoutes.exists("GET", "/api/registrations/calendars/abc"));
        assertFalse(apiRoutes.exists("OPTIONS", "/api/registrations/calendars"));
        assertFalse(apiRoutes.exists("GET", "/index.html"));
        assertFalse(apiRoutes.exists(null, "/api/health"));
    }
}

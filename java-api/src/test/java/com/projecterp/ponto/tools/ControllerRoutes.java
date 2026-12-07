package com.projecterp.ponto.tools;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.http.server.PathContainer;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/*
 * The route table of the API for the tools that run WITHOUT a Spring context (no database): the route lister of
 * tools/teste (RouteLister, run from the jar), the OpenAPI generator and the route checks of RouteTablesTest. Read from
 * the @RestController annotations of com.projecterp.ponto.controllers. At runtime the API uses Spring's own table
 * (RequestMappingHandlerMapping, components/http/MvcApiRoutes); ControllerRoutesTest proves both are the same.
 */
public final class ControllerRoutes {
    public static final String CONTROLLERS_PACKAGE = "com.projecterp.ponto.controllers";

    /** method + full path pattern (Spring syntax, e.g. /api/registrations/calendars/{id:\d+}) + the controller method */
    public record Route(String method, String pattern, PathPattern parsed, Method handler) {}

    private static final ControllerRoutes INSTANCE = new ControllerRoutes(scan());

    private final List<Route> routes;

    ControllerRoutes(List<Route> routes) {
        this.routes = List.copyOf(routes);
    }

    public static ControllerRoutes get() {
        return INSTANCE;
    }

    public List<Route> routes() {
        return routes;
    }

    /** the route for this method and raw path, or null (HEAD uses the GET route, as Spring MVC does; never OPTIONS) */
    public Route find(String method, String rawPath) {
        if (method == null || rawPath == null || "OPTIONS".equals(method)) return null;
        String m = "HEAD".equals(method) ? "GET" : method;
        PathContainer path = PathContainer.parsePath(rawPath);
        for (Route r : routes) if (r.method().equals(m) && r.parsed().matches(path)) return r;
        return null;
    }

    /** every @RestController of the controllers package, sorted by path and method */
    static List<Route> scan() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Route> found = new ArrayList<>();
        for (BeanDefinition d : scanner.findCandidateComponents(CONTROLLERS_PACKAGE)) {
            Class<?> type = ClassUtils.resolveClassName(d.getBeanClassName(), ControllerRoutes.class.getClassLoader());
            found.addAll(routesOf(type));
        }
        found.sort(Comparator.comparing(Route::pattern).thenComparing(Route::method));
        return found;
    }

    static List<Route> routesOf(Class<?> controller) {
        RequestMapping base = AnnotatedElementUtils.findMergedAnnotation(controller, RequestMapping.class);
        List<String> prefixes = base == null || base.path().length == 0 ? List.of("") : Arrays.asList(base.path());
        List<Route> out = new ArrayList<>();
        for (Method m : controller.getDeclaredMethods()) {
            RequestMapping rm = AnnotatedElementUtils.findMergedAnnotation(m, RequestMapping.class);
            if (rm == null) continue;
            List<String> paths = rm.path().length == 0 ? List.of("") : Arrays.asList(rm.path());
            for (RequestMethod method : rm.method())
                for (String prefix : prefixes)
                    for (String p : paths) {
                        String full = prefix + p;
                        out.add(new Route(method.name(), full, PathPatternParser.defaultInstance.parse(full), m));
                    }
        }
        return out;
    }
}

package com.projecterp.ponto.components.http;

import com.projecterp.ponto.services.ai.ApiRoutes;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

/**
 * The route table of the API for the services (Maya): Spring's own table (RequestMappingHandlerMapping
 * .getHandlerMethods()), restricted to the @RestController routes of the controllers package (not the fallback "/**").
 * HEAD uses the GET route, as Spring MVC does; OPTIONS is never a route (the preflight is Spring Security's CORS).
 */
@Component
public class MvcApiRoutes implements ApiRoutes {
    static final String CONTROLLERS_PACKAGE = "com.projecterp.ponto.controllers.";

    /** one method + path pattern of a controller */
    public record Route(String method, PathPattern pattern) {}

    private final RequestMappingHandlerMapping mapping;
    private volatile List<Route> routes;

    public MvcApiRoutes(@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mapping) {
        this.mapping = mapping;
    }

    /** every controller route, read once from the handler mapping */
    public List<Route> routes() {
        List<Route> r = routes;
        if (r == null) {
            List<Route> found = new ArrayList<>();
            mapping.getHandlerMethods().forEach((info, handler) -> {
                Class<?> type = handler.getBeanType();
                if (!type.getName().startsWith(CONTROLLERS_PACKAGE) || !type.isAnnotationPresent(RestController.class))
                    return;
                for (RequestMethod m : info.getMethodsCondition().getMethods())
                    for (PathPattern p : info.getPathPatternsCondition().getPatterns())
                        found.add(new Route(m.name(), p));
            });
            routes = r = List.copyOf(found);
        }
        return r;
    }

    @Override
    public boolean exists(String method, String path) {
        if (method == null || path == null || "OPTIONS".equals(method)) return false;
        int query = path.indexOf('?');
        PathContainer p = PathContainer.parsePath(query >= 0 ? path.substring(0, query) : path);
        String m = "HEAD".equals(method) ? "GET" : method;
        for (Route r : routes()) if (r.method().equals(m) && r.pattern().matches(p)) return true;
        return false;
    }
}

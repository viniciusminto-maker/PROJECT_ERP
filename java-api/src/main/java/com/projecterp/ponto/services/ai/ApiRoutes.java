package com.projecterp.ponto.services.ai;

/**
 * The routes the API registers: Spring's own table (RequestMappingHandlerMapping), implemented by
 * components/http/MvcApiRoutes. The Maya checks against it every route it proposes, so a renamed route cannot be
 * proposed.
 */
public interface ApiRoutes {
    /** is there a route for this method and path (query string ignored)? */
    boolean exists(String method, String path);
}

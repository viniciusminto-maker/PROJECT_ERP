package com.projecterp.ponto.components.http;

import com.projecterp.ponto.exceptions.ErrorResponses;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/*
 * What no route of the API answers (the lowest-priority mapping, "/**", every method):
 *   - under /api: 404 "rota não encontrada" in the error format of the API (also a known path with another method);
 *     the security chain already asked for the credentials (401 without them, as always);
 *   - elsewhere: a file of the web panel (PanelFiles) or the final 404 page ("Cannot GET /x").
 * Not a @RestController and outside the controllers package: it is not an API route (MvcApiRoutes, ControllerRoutes, OpenAPI).
 */
@Controller
@RequiredArgsConstructor
public class FallbackController {
    private final PanelFiles panelFiles;

    @RequestMapping(
            path = "/**",
            method = {
                RequestMethod.GET,
                RequestMethod.HEAD,
                RequestMethod.POST,
                RequestMethod.PUT,
                RequestMethod.PATCH,
                RequestMethod.DELETE
            })
    public void fallback(HttpServletRequest request, HttpServletResponse response)
            throws IOException, ServletException {
        if (RequestEntryFilter.isApi(request.getRequestURI())) {
            ErrorResponses.write(response, 404, "rota não encontrada", "NOT_FOUND");
            return;
        }
        if (!panelFiles.serve(request, response)) PanelFiles.notFound(request, response);
    }
}

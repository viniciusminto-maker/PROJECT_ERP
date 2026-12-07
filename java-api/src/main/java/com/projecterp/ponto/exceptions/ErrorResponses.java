package com.projecterp.ponto.exceptions;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/*
 * The error body of every migrated route: { "status": 403, "message": "...", "code": "...", "errors"|"details": ... }.
 * The message is the text the user sees (PT-BR); "code" is a stable English identifier for the clients. Never a stack
 * trace, SQL or an internal exception message.
 */
public final class ErrorResponses {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ErrorResponses() {}

    public static Map<String, Object> body(int status, String message, String code, String extraKey, Object extra) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", status);
        body.put("message", message);
        if (code != null) body.put("code", code);
        if (extraKey != null && extra != null) body.put(extraKey, extra);
        return body;
    }

    /** writes the error body straight to the servlet response (filters, before Spring MVC) */
    public static void write(HttpServletResponse response, int status, String message, String code) throws IOException {
        if (response.isCommitted()) return;
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(JSON.writeValueAsBytes(body(status, message, code, null, null)));
        // committed now: a filter that answered (CSRF, expired session...) is not overwritten by a later 401/403
        response.flushBuffer();
    }
}

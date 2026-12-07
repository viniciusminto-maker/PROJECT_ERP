package com.projecterp.ponto.security;

import java.time.Duration;
import java.util.List;
import org.springframework.http.ResponseCookie;

/*
 * Sessão do painel em cookie (BFF, revisão de 29/10/2026): o token nunca passa pelo JavaScript do painel.
 *   - projecterp_s     token da sessão      HttpOnly, SameSite=Strict, Path=/api
 *   - projecterp_r     refresh              HttpOnly, SameSite=Strict, Path=/api/auth
 *   - projecterp_csrf  anti-CSRF (legível)  SameSite=Strict, Path=/  — o painel devolve no cabeçalho X-CSRF em toda escrita;
 *                  é o HMAC do token com a chave do servidor (Mfa.opaco): não precisa guardar e não serve para outra sessão.
 * Secure when the connection is HTTPS (direct or through the proxy, X-Forwarded-Proto). The app and the integrations keep
 * the Authorization header (Bearer/Device); only the panel asks for cookies, with "X-Client: panel" (ClientRequest).
 */
public final class SessionCookie {
    private SessionCookie() {}

    public static final String SESSION = "projecterp_s", REFRESH = "projecterp_r", CSRF = "projecterp_csrf";

    public static String csrfFor(String token) {
        return Mfa.opaque("csrf:" + token);
    }

    /** the three cookies of a new session (the panel never sees the tokens) */
    public static List<ResponseCookie> deliver(
            String token, String refreshToken, Duration sessionTtl, Duration refreshTtl, boolean secure) {
        return List.of(
                cookie(SESSION, token, "/api", sessionTtl, true, secure),
                cookie(REFRESH, refreshToken, "/api/auth", refreshTtl, true, secure),
                cookie(CSRF, csrfFor(token), "/", refreshTtl, false, secure));
    }

    /** the same three cookies, expired */
    public static List<ResponseCookie> clear(boolean secure) {
        return List.of(
                cookie(SESSION, "", "/api", Duration.ZERO, true, secure),
                cookie(REFRESH, "", "/api/auth", Duration.ZERO, true, secure),
                cookie(CSRF, "", "/", Duration.ZERO, false, secure));
    }

    private static ResponseCookie cookie(
            String name, String value, String path, Duration maxAge, boolean httpOnly, boolean secure) {
        return ResponseCookie.from(name, value)
                .path(path)
                .maxAge(maxAge)
                .httpOnly(httpOnly)
                .secure(secure)
                .sameSite("Strict")
                .build();
    }

    /** the value of a cookie of the request ("" when absent) */
    public static String readCookie(jakarta.servlet.http.HttpServletRequest http, String name) {
        String c = joined(http, "cookie");
        if (c == null) return "";
        for (String p : c.split(";")) {
            int i = p.indexOf('=');
            if (i > 0 && p.substring(0, i).trim().equals(name))
                return p.substring(i + 1).trim();
        }
        return "";
    }

    /** a write (not GET/HEAD/OPTIONS) with a cookie session: the X-CSRF header must match the token */
    public static boolean csrfOk(jakarta.servlet.http.HttpServletRequest http, String token) {
        String m = http.getMethod();
        if (m.equals("GET") || m.equals("HEAD") || m.equals("OPTIONS")) return true;
        String h = Js0.str(joined(http, "x-csrf"));
        return !h.isEmpty()
                && java.security.MessageDigest.isEqual(
                        h.getBytes(), csrfFor(token).getBytes());
    }

    /** pequeno ajudante sem depender do Js (nulo vira "") */
    private static final class Js0 {
        static String str(String s) {
            return s == null ? "" : s.trim();
        }
    }

    /** every value of a header joined with ", " (as the legacy Request.header does); null when absent */
    static String joined(jakarta.servlet.http.HttpServletRequest http, String name) {
        java.util.List<String> l = java.util.Collections.list(http.getHeaders(name));
        return l.isEmpty() ? null : String.join(", ", l);
    }
}

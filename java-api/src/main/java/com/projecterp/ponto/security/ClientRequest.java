package com.projecterp.ponto.security;

import com.projecterp.ponto.utils.Network;
import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/*
 * What the controllers of the Spring MVC routes need to know about the connection itself (client IP, HTTPS, host, the
 * panel marker and the session token), read from the current servlet request. Kept in security/ so the controllers stay
 * free of the servlet API (ArchitectureTest).
 */
public final class ClientRequest {
    private static final Pattern BEARER = Pattern.compile("^Bearer\\s+", Pattern.CASE_INSENSITIVE);

    /** the panel asks for the session in cookies with this header */
    public static final String PANEL_HEADER = "X-Client";

    public static final String PANEL_VALUE = "panel";

    private ClientRequest() {}

    static HttpServletRequest current() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a) return a.getRequest();
        throw new IllegalStateException("outside an HTTP request");
    }

    /** the caller's IP of the current request */
    public static String ip() {
        return ip(current());
    }

    /**
     * The caller's IP: a connection from outside = its own IP. From this machine = the local proxy, which APPENDS the IP
     * of who arrived at the end of X-Forwarded-For: only the last item counts (the earlier ones come from the client and
     * can be forged). CF-Connecting-IP is not accepted.
     */
    public static String ip(HttpServletRequest http) {
        String direct = http.getRemoteAddr();
        if (direct.startsWith("::ffff:")) direct = direct.substring(7);
        if (direct.equals("0:0:0:0:0:0:0:1")) direct = "::1";
        boolean local = direct.equals("127.0.0.1") || direct.equals("::1");
        if (!local) return direct;
        java.util.List<String> values = java.util.Collections.list(http.getHeaders("x-forwarded-for"));
        String xff = String.join(", ", values);
        if (xff.isBlank()) return direct;
        String[] p = xff.split(",");
        String last = p[p.length - 1].trim();
        return last.isEmpty() ? direct : last.substring(0, Math.min(last.length(), MAX_IP));
    }

    private static final int MAX_IP = 60;

    /** HTTPS directly or through the local proxy (X-Forwarded-Proto) */
    public static boolean secure() {
        HttpServletRequest r = current();
        if (r.isSecure()) return true;
        String p = r.getHeader("x-forwarded-proto");
        return p != null && p.split(",")[0].trim().equalsIgnoreCase("https");
    }

    /** the request came from the web panel (session in HttpOnly cookies) */
    public static boolean panel() {
        String h = current().getHeader(PANEL_HEADER);
        return h != null && PANEL_VALUE.equalsIgnoreCase(h.trim());
    }

    /** "http" or "https" as the client used it (X-Forwarded-Proto only from the local proxy) */
    public static String protocol() {
        HttpServletRequest r = current();
        String proto = r.isSecure() ? "https" : "http";
        if (!Network.local(r.getRemoteAddr())) return proto;
        String h = r.getHeader("x-forwarded-proto");
        if (h == null || h.isEmpty()) return proto;
        int i = h.indexOf(',');
        return (i != -1 ? h.substring(0, i) : h).trim();
    }

    /** the Host header ("" when absent) */
    public static String host() {
        String h = current().getHeader("host");
        return h == null ? "" : h;
    }

    /** the session token of this request: "Authorization: Bearer" or, from the panel, the session cookie ("" = none) */
    public static String sessionToken() {
        HttpServletRequest r = current();
        String h = r.getHeader("authorization");
        String t = BEARER.matcher(h == null ? "" : h).replaceFirst("").trim();
        if (!t.isEmpty() && !t.regionMatches(true, 0, "Device", 0, 6)) return t;
        return t.isEmpty() ? SessionCookie.readCookie(r, SessionCookie.SESSION) : "";
    }

    /** the session came in the panel cookie (no "Authorization: Bearer" header) */
    public static boolean sessionInCookie() {
        String h = current().getHeader("authorization");
        return BEARER.matcher(h == null ? "" : h).replaceFirst("").trim().isEmpty();
    }

    /** the refresh cookie of the panel ("" = none) */
    public static String refreshCookie() {
        return SessionCookie.readCookie(current(), SessionCookie.REFRESH);
    }
}

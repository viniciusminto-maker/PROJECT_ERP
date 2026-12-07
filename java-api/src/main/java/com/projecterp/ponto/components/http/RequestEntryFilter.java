package com.projecterp.ponto.components.http;

import com.projecterp.ponto.exceptions.ErrorResponses;
import com.projecterp.ponto.security.AdminPort;
import com.projecterp.ponto.services.auth.SessionService;
import com.projecterp.ponto.utils.Network;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.web.filter.OncePerRequestFilter;

/*
 * The first filter of every request (API and panel), the entry steps of the API in this order:
 *   1) the security headers;
 *   2) /api/admin/* only on the administration port (404 on the public one);
 *   3) the body: up to 50 MB, and above 1 MB only with a VALID credential (checked before reading it).
 * Then the request goes on to Spring Security (CORS by security/ApiCors, authentication, authorization) and Spring MVC
 * (the API routes, the panel files and the final 404).
 */
public final class RequestEntryFilter extends OncePerRequestFilter {
    static final long MAX_BODY = 50L * 1024 * 1024;
    static final long MAX_ANONYMOUS_BODY = 1024L * 1024;
    private static final Pattern DEVICE = Pattern.compile("^Device\\s+", Pattern.CASE_INSENSITIVE);
    private static final String HSTS = "max-age=31536000";

    private final SessionService sessions;

    public RequestEntryFilter(SessionService sessions) {
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean api = isApi(request.getRequestURI());
        securityHeaders(request, response);
        if (api) response.setHeader("Cache-Control", "private, no-cache"); // personal data: no shared cache
        if (api && !AdminPort.allows(request.getRequestURI(), request.getLocalPort())) {
            ErrorResponses.write(response, 404, "rota não encontrada", "NOT_FOUND");
            return;
        }
        long length = request.getContentLengthLong();
        // review A4: a body above 1 MB without a valid credential (login, refresh...) is refused before it is read
        if (length > MAX_BODY || length > MAX_ANONYMOUS_BODY && !hasValidCredential(request)) {
            refuse(request, response, api, 413, "Envio grande demais.", "PAYLOAD_TOO_LARGE", "Payload Too Large");
            return;
        }
        chain.doFilter(length >= 0 ? request : new LimitedBodyRequest(request), response);
    }

    /** "/api" or "/api/..." (any case) */
    static boolean isApi(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        return p.equals("/api") || p.startsWith("/api/");
    }

    /* ---------------- headers and body ---------------- */

    static void securityHeaders(HttpServletRequest request, HttpServletResponse response) {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "SAMEORIGIN");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("Permissions-Policy", "camera=(self), geolocation=(self), microphone=()");
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        String proto = request.getHeader("x-forwarded-proto");
        String firstProto = proto == null ? null : proto.split(",")[0].trim();
        boolean secure = request.isSecure() || Network.local(request.getRemoteAddr()) && "https".equals(firstProto);
        if (secure || "https".equals(proto)) response.setHeader("Strict-Transport-Security", HSTS);
    }

    /** an active session or an active device (only to accept a body above 1 MB; it decides nothing else) */
    private boolean hasValidCredential(HttpServletRequest request) {
        try {
            String header = request.getHeader("authorization");
            if (header != null && DEVICE.matcher(header).find()) {
                String token = DEVICE.matcher(header).replaceFirst("").trim();
                return !token.isEmpty() && sessions.device(token) != null;
            }
            String token = sessionToken(request);
            return !token.isEmpty() && sessions.resolve(token) != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static String sessionToken(HttpServletRequest request) {
        String h = request.getHeader("authorization");
        String t = (h == null ? "" : h).replaceFirst("(?i)^Bearer\\s+", "").trim();
        if (!t.isEmpty()) return t;
        return com.projecterp.ponto.security.SessionCookie.readCookie(
                request, com.projecterp.ponto.security.SessionCookie.SESSION);
    }

    /** the error before the route: JSON on the API, the final HTML page on the panel */
    private static void refuse(
            HttpServletRequest request,
            HttpServletResponse response,
            boolean api,
            int status,
            String message,
            String code,
            String panelText)
            throws IOException {
        if (api) ErrorResponses.write(response, status, message, code);
        else PanelFiles.sendFinalError(request, response, status, panelText);
    }

    /** a body without Content-Length (chunked) stops being read past the 50 MB limit */
    static final class LimitedBodyRequest extends HttpServletRequestWrapper {
        LimitedBodyRequest(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            ServletInputStream in = super.getInputStream();
            return new ServletInputStream() {
                private long read;

                @Override
                public int read() throws IOException {
                    int b = in.read();
                    if (b >= 0) count(1);
                    return b;
                }

                @Override
                public int read(byte[] b, int off, int len) throws IOException {
                    int n = in.read(b, off, len);
                    if (n > 0) count(n);
                    return n;
                }

                private void count(int n) throws IOException {
                    read += n;
                    if (read > MAX_BODY) throw new IOException("request body over " + MAX_BODY + " bytes");
                }

                @Override
                public boolean isFinished() {
                    return in.isFinished();
                }

                @Override
                public boolean isReady() {
                    return in.isReady();
                }

                @Override
                public void setReadListener(ReadListener listener) {
                    in.setReadListener(listener);
                }
            };
        }
    }
}

package com.projecterp.ponto.security;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

/*
 * CORS of the API, applied by Spring Security (.cors() in SecurityConfiguration). An origin is accepted when it is:
 *   - in CORS_ORIGINS (comma separated; "*" accepts any);
 *   - the API's own address (Host / X-Forwarded-Host): the panel served by the API itself or behind the proxy;
 *   - localhost, a private IPv4 address (10/8, 172.16/12, 192.168/16, 127/8) or the app webviews (capacitor://localhost,
 *     ionic://localhost), with any port.
 * A single-label host (http://anything) is NOT accepted any more: it used to echo the origin of any name on the network.
 * No Access-Control-Allow-Credentials: the token travels in a header, never through a cross-site cookie (review N22).
 */
public final class ApiCors implements CorsConfigurationSource {
    static final Pattern LOCAL_ORIGIN = Pattern.compile(
            "^(https?://(localhost|127\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}"
                    + "|192\\.168\\.\\d{1,3}\\.\\d{1,3}|172\\.(1[6-9]|2\\d|3[01])\\.\\d{1,3}\\.\\d{1,3})(:\\d{1,5})?"
                    + "|capacitor://localhost|ionic://localhost)$",
            Pattern.CASE_INSENSITIVE);
    static final List<String> METHODS = List.of("GET", "HEAD", "PUT", "PATCH", "POST", "DELETE");

    private final List<String> configured;

    public ApiCors(String corsOrigins) {
        this.configured = Arrays.stream((corsOrigins == null ? "" : corsOrigins).split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Override
    public CorsConfiguration getCorsConfiguration(HttpServletRequest request) {
        String ownHost = ownHost(request);
        CorsConfiguration c = new CorsConfiguration() {
            @Override
            public String checkOrigin(String origin) {
                return allowed(origin, ownHost) ? origin : null;
            }
        };
        c.setAllowedMethods(METHODS);
        c.addAllowedHeader(CorsConfiguration.ALL);
        c.setAllowCredentials(false);
        return c;
    }

    boolean allowed(String origin, String ownHost) {
        if (origin == null || origin.isEmpty()) return false;
        return configured.contains("*")
                || configured.contains(origin)
                || LOCAL_ORIGIN.matcher(origin).matches()
                || sameHost(origin, ownHost);
    }

    /** host[:port] the browser used to reach the API (X-Forwarded-Host behind the proxy, else Host) */
    static String ownHost(HttpServletRequest request) {
        String h = request.getHeader("x-forwarded-host");
        if (h == null || h.isBlank()) h = request.getHeader("host");
        return h == null ? "" : h.split(",")[0].trim().toLowerCase(Locale.ROOT);
    }

    /** the origin is the API's own address (default ports left out, as the Host header does) */
    static boolean sameHost(String origin, String ownHost) {
        try {
            URI u = new URI(origin);
            if (u.getHost() == null || ownHost.isEmpty()) return false;
            boolean defaultPort = ("http".equalsIgnoreCase(u.getScheme()) && u.getPort() == 80)
                    || ("https".equalsIgnoreCase(u.getScheme()) && u.getPort() == 443);
            String host = u.getPort() >= 0 && !defaultPort ? u.getHost() + ":" + u.getPort() : u.getHost();
            return host.toLowerCase(Locale.ROOT).equals(ownHost);
        } catch (URISyntaxException e) {
            return false;
        }
    }
}

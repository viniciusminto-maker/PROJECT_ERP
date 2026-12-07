package com.projecterp.ponto.configuration;

import com.projecterp.ponto.utils.HashUtils;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

/**
 * Spring's ShallowEtagHeaderFilter on the API answers, with the value and the scope the legacy router used
 * (components/http/Response): "W/" + hex length + "-" + first 27 chars of base64 SHA-256 of the body, only on a non-empty
 * 2xx JSON answer to GET/HEAD (binary downloads, errors and writes keep no ETag), and a request with Cache-Control:
 * no-cache never gets a 304. Not under /api (the panel files have their own ETag) nor on the streamed answer of the Maya.
 */
@Component
public class JsonEtagFilter extends ShallowEtagHeaderFilter {
    private static final Pattern NO_CACHE = Pattern.compile("(?:^|,)\\s*?no-cache\\s*?(?:,|$)");

    /** answers streamed while they are produced (buffering them would hold the whole answer) */
    static final Set<String> STREAMED_ROUTES = Set.of("/api/ai/chat");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/") || STREAMED_ROUTES.contains(path);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String cacheControl = request.getHeader("Cache-Control");
        boolean noCache = cacheControl != null && NO_CACHE.matcher(cacheControl).find();
        super.doFilterInternal(noCache ? new WithoutIfNoneMatch(request) : request, response, chain);
    }

    @Override
    protected boolean isEligibleForEtag(
            HttpServletRequest request, HttpServletResponse response, int status, InputStream body) {
        String method = request.getMethod();
        String type = response.getContentType();
        String cacheControl = response.getHeader("Cache-Control");
        try {
            return !response.isCommitted()
                    && status >= 200
                    && status < 300
                    && ("GET".equals(method) || "HEAD".equals(method))
                    && response.getHeader("ETag") == null
                    && type != null
                    && type.startsWith("application/json")
                    && (cacheControl == null || !cacheControl.contains("no-store"))
                    && body.available() > 0;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    protected String generateETagHeaderValue(InputStream body, boolean weak) throws IOException {
        return etag(body.readAllBytes());
    }

    static String etag(byte[] body) {
        String hash = HashUtils.sha256Base64(body).substring(0, 27);
        return "W/\"" + Integer.toHexString(body.length) + "-" + hash + "\"";
    }

    /** a no-cache request: Spring's 304 check does not see its If-None-Match */
    private static final class WithoutIfNoneMatch extends HttpServletRequestWrapper {
        WithoutIfNoneMatch(HttpServletRequest request) {
            super(request);
        }

        private static boolean hidden(String name) {
            return "If-None-Match".equalsIgnoreCase(name);
        }

        @Override
        public String getHeader(String name) {
            return hidden(name) ? null : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            return hidden(name) ? Collections.emptyEnumeration() : super.getHeaders(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            return Collections.enumeration(Collections.list(super.getHeaderNames()).stream()
                    .filter(n -> !hidden(n))
                    .toList());
        }
    }
}

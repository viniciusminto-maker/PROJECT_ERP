package com.projecterp.ponto.components.http;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.configuration.AppConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.servlet.resource.ResourceHttpRequestHandler;
import org.springframework.web.util.UriUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/*
 * The web panel served by the API itself, from dist/<PANEL_ENV>. The file is answered by Spring's
 * ResourceHttpRequestHandler (file: location and its path checks, ETag/Last-Modified with 304, Range 206/416, HEAD);
 * this class only adds what the panel was always served with and Spring does differently:
 *   - the weak ETag W/"size-mtime" (hex) and the types of mime-send.json (unknown extension: application/octet-stream);
 *   - Cache-Control no-cache on html/js/css/json, else public, max-age=0 (also on the 304);
 *   - "/" and "folder/" answer the folder's index.html, a folder without the trailing slash -> 301, dotfiles -> 404;
 *   - what Spring does not apply on a GET: If-Match / If-Unmodified-Since (412) and If-Range; a request with
 *     Cache-Control: no-cache never gets a 304; a Range of another unit or with several parts gets the whole file;
 *   - the error pages (412, 416, the final 404 "Cannot GET /x") in HTML with Content-Security-Policy default-src 'none'.
 * There is no fallback of unknown paths to index.html: the panel routes by "#" (web/src/app/routes.tsx).
 */
@Component
public class PanelFiles {
    private static final Pattern NO_CACHE_FILE = Pattern.compile("\\.(html|js|css|json)$");
    private static final Pattern NO_CACHE_REQUEST = Pattern.compile("(?:^|,)\\s*?no-cache\\s*?(?:,|$)");
    private static final Pattern BYTES = Pattern.compile("^ *bytes=");
    private static final String CSP_NONE = "default-src 'none'";

    private final ApiProperties properties;
    private final JsonMapper json;
    private volatile FileHandler handler;

    public PanelFiles(ApiProperties properties, JsonMapper json) {
        this.properties = properties;
        this.json = json;
    }

    /** Spring's file handler for one panel folder, with the panel's ETag and types */
    private static final class FileHandler extends ResourceHttpRequestHandler {
        private final Path root;
        private final Map<String, MediaType> types;

        FileHandler(Path root, Map<String, MediaType> types) {
            this.root = root;
            this.types = types;
            setLocations(List.of(new FileSystemResource(root + "/")));
            setEtagGenerator(resource -> {
                try {
                    return etag(resource.getFile().toPath());
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }

        @Override
        protected MediaType getMediaType(HttpServletRequest request, Resource resource) {
            return type(types, resource.getFilename());
        }
    }

    /** the handler of dist/<PANEL_ENV> (the project root comes from AppConfig, loaded at startup) */
    private FileHandler handler() {
        FileHandler h = handler;
        if (h == null) {
            Path project = AppConfig.root() == null ? Path.of("") : AppConfig.root();
            handler = h =
                    build(project.resolve("dist").resolve(properties.server().panelEnv()));
        }
        return h;
    }

    private FileHandler build(Path folder) {
        Map<String, MediaType> types = new HashMap<>();
        try (InputStream in = PanelFiles.class.getResourceAsStream("/mime-send.json")) {
            json.readValue(in.readAllBytes(), new TypeReference<Map<String, String>>() {})
                    .forEach((ext, type) -> types.put(ext, MediaType.parseMediaType(type)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        FileHandler h = new FileHandler(folder.toAbsolutePath().normalize(), types);
        try {
            h.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return h;
    }

    /** tests: serve the panel from another folder (null: back to dist/<PANEL_ENV>) */
    void useRoot(Path folder) {
        handler = folder == null ? null : build(folder);
    }

    /** the type by extension (what follows the last ".", "/" or "\"), as the panel was always served */
    static MediaType type(Map<String, MediaType> types, String name) {
        String ext = (name == null ? "" : name).replaceFirst("^.*[./\\\\]", "").toLowerCase(Locale.ROOT);
        return types.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM);
    }

    /** W/"size-mtime" in hex, mtime in milliseconds */
    static String etag(Path file) throws IOException {
        BasicFileAttributes at = Files.readAttributes(file, BasicFileAttributes.class);
        return "W/\"" + Long.toHexString(at.size()) + "-" + Long.toHexString(millis(at)) + "\"";
    }

    private static long millis(BasicFileAttributes at) {
        Instant m = at.lastModifiedTime().toInstant();
        return Math.round(m.getEpochSecond() * 1000.0 + m.getNano() / 1e6);
    }

    /** answers a GET/HEAD with a file of the panel; false when there is no such file (the caller sends the 404) */
    public boolean serve(HttpServletRequest req, HttpServletResponse res) throws IOException, ServletException {
        if (!"GET".equals(req.getMethod()) && !"HEAD".equals(req.getMethod())) return false;
        FileHandler files = handler();
        String raw = req.getRequestURI();
        Path target;
        try {
            String path = UriUtils.decode(raw, StandardCharsets.UTF_8);
            if (path.indexOf('\0') >= 0) return false;
            for (String part : path.split("[\\\\/]")) if (part.length() > 1 && part.charAt(0) == '.') return false;
            target = files.root.resolve(path.replaceAll("^[/\\\\]+", "")).normalize();
        } catch (IllegalArgumentException e) { // a bad escape, or InvalidPathException
            return false;
        }
        if (!target.startsWith(files.root)) return false;
        String lookup = raw;
        if (raw.endsWith("/")) {
            target = target.resolve("index.html");
            lookup = raw + "index.html";
        } else if (Files.isDirectory(target)) {
            redirect(req, res);
            return true;
        }
        if (!Files.isRegularFile(target)) return false;

        String etag = etag(target);
        long lastModified = Files.getLastModifiedTime(target).toMillis() / 1000 * 1000;
        res.setHeader(
                "Cache-Control", NO_CACHE_FILE.matcher(target.toString()).find() ? "no-cache" : "public, max-age=0");
        res.setHeader("Accept-Ranges", "bytes");
        if (preconditionFailed(req, etag, lastModified)) {
            res.setHeader("ETag", etag);
            res.setDateHeader("Last-Modified", lastModified);
            sendFinalError(req, res, 412, "Precondition Failed");
            return true;
        }
        HttpServletRequest request = new ChangedHeadersRequest(req, changedHeaders(req, etag, lastModified));
        request.setAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE, lookup);
        try {
            files.handleRequest(request, new ErrorPageResponse(req, res));
        } catch (NoResourceFoundException e) {
            return false;
        }
        return true;
    }

    /**
     * the request headers Spring must see differently (null = hidden): no conditionals on a no-cache request,
     * If-None-Match "*" as the file's own tag (Spring honours "*" only on writes), no Range the panel never honoured
     */
    private static Map<String, String> changedHeaders(HttpServletRequest req, String etag, long lastModified) {
        Map<String, String> changed = new HashMap<>();
        String cacheControl = req.getHeader("cache-control");
        String noneMatch = req.getHeader("if-none-match");
        if (cacheControl != null && NO_CACHE_REQUEST.matcher(cacheControl).find()) {
            changed.put("if-none-match", null);
            changed.put("if-modified-since", null);
        } else if (noneMatch != null && noneMatch.trim().equals("*")) changed.put("if-none-match", etag);
        String range = req.getHeader("range");
        if (range != null
                && (!BYTES.matcher(range).find() || range.indexOf(',') >= 0 || !rangeFresh(req, etag, lastModified)))
            changed.put("range", null);
        return changed;
    }

    private static boolean preconditionFailed(HttpServletRequest req, String etag, long lastModified) {
        String match = req.getHeader("if-match");
        if (match != null && !match.isEmpty()) return !match.equals("*") && !matchesEtag(match, etag);
        long unmodifiedSince = httpDate(req.getHeader("if-unmodified-since"));
        return unmodifiedSince >= 0 && lastModified > unmodifiedSince;
    }

    private static boolean rangeFresh(HttpServletRequest req, String etag, long lastModified) {
        String ifRange = req.getHeader("if-range");
        if (ifRange == null || ifRange.isEmpty()) return true;
        if (ifRange.indexOf('"') != -1) return ifRange.contains(etag);
        long since = httpDate(ifRange);
        return since >= 0 && lastModified <= since;
    }

    private static boolean matchesEtag(String header, String etag) {
        for (String m : header.split("[ ,]+"))
            if (!m.isEmpty() && (m.equals(etag) || m.equals("W/" + etag) || ("W/" + m).equals(etag))) return true;
        return false;
    }

    /** milliseconds of an HTTP date, -1 when absent or invalid */
    private static long httpDate(String s) {
        if (s == null) return -1;
        try {
            return ZonedDateTime.parse(s.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant()
                    .toEpochMilli();
        } catch (DateTimeParseException e) {
            return -1;
        }
    }

    /** the request with some headers hidden or replaced */
    private static final class ChangedHeadersRequest extends HttpServletRequestWrapper {
        private final Map<String, String> changed;

        ChangedHeadersRequest(HttpServletRequest request, Map<String, String> changed) {
            super(request);
            this.changed = changed;
        }

        private boolean changes(String name) {
            return name != null && changed.containsKey(name.toLowerCase(Locale.ROOT));
        }

        @Override
        public String getHeader(String name) {
            return changes(name) ? changed.get(name.toLowerCase(Locale.ROOT)) : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            if (!changes(name)) return super.getHeaders(name);
            String value = getHeader(name);
            return value == null ? Collections.emptyEnumeration() : Collections.enumeration(List.of(value));
        }

        @Override
        public long getDateHeader(String name) {
            return changes(name) ? -1 : super.getDateHeader(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            return Collections.enumeration(Collections.list(super.getHeaderNames()).stream()
                    .filter(n -> !changes(n) || getHeader(n) != null)
                    .toList());
        }
    }

    /** Spring's sendError (416 of an impossible Range) becomes the HTML error page of the panel */
    private static final class ErrorPageResponse extends HttpServletResponseWrapper {
        private final HttpServletRequest request;

        ErrorPageResponse(HttpServletRequest request, HttpServletResponse response) {
            super(response);
            this.request = request;
        }

        @Override
        public void sendError(int status) throws IOException {
            String text = status == 416
                    ? "Range Not Satisfiable"
                    : HttpStatus.valueOf(status).getReasonPhrase();
            sendFinalError(request, (HttpServletResponse) getResponse(), status, text);
        }

        @Override
        public void sendError(int status, String message) throws IOException {
            sendError(status);
        }
    }

    /* ---------------- the HTML pages ---------------- */

    /** a folder without the trailing slash: 301 to the same address with it (query kept) */
    private static void redirect(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String q = req.getQueryString();
        String location = encodeUrl(collapseSlashes(req.getRequestURI() + "/") + (q != null ? "?" + q : ""));
        byte[] b = htmlDocument("Redirecting", "Redirecting to " + escapeHtml(location))
                .getBytes(StandardCharsets.UTF_8);
        res.setStatus(301);
        res.setHeader("Content-Type", "text/html; charset=UTF-8");
        res.setContentLength(b.length);
        res.setHeader("Content-Security-Policy", CSP_NONE);
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Location", location);
        if (!"HEAD".equals(req.getMethod())) res.getOutputStream().write(b);
    }

    /** the final 404: "Cannot GET /x" */
    public static void notFound(HttpServletRequest req, HttpServletResponse res) throws IOException {
        String p = req.getRequestURI();
        sendFinalError(req, res, 404, "Cannot " + req.getMethod() + " " + encodeUrl(p == null ? "resource" : p));
    }

    /** an error page of the panel side (HTML, CSP default-src 'none'); a 416 keeps its Content-Range */
    public static void sendFinalError(HttpServletRequest req, HttpServletResponse res, int status, String message)
            throws IOException {
        if (res.isCommitted()) return;
        String body = escapeHtml(message).replaceAll("\\n", "<br>").replaceAll("\\x20{2}", " &nbsp;");
        byte[] b = htmlDocument("Error", body).getBytes(StandardCharsets.UTF_8);
        res.setStatus(status);
        res.setHeader("Content-Security-Policy", CSP_NONE);
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("Content-Type", "text/html; charset=utf-8");
        res.setContentLength(b.length);
        if (!"HEAD".equals(req.getMethod())) res.getOutputStream().write(b);
    }

    private static String htmlDocument(String title, String body) {
        return "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n<title>" + title
                + "</title>\n</head>\n<body>\n<pre>" + body + "</pre>\n</body>\n</html>\n";
    }

    private static String collapseSlashes(String s) {
        int i = 0;
        while (i < s.length() && s.charAt(i) == '/') i++;
        return i > 1 ? "/" + s.substring(i) : s;
    }

    static String escapeHtml(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray())
            switch (c) {
                case '"' -> sb.append("&quot;");
                case '&' -> sb.append("&amp;");
                case '\'' -> sb.append("&#39;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                default -> sb.append(c);
            }
        return sb.toString();
    }

    /** encodes what cannot go in a URL, without encoding again what is already encoded (as the 404 always showed) */
    static String encodeUrl(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%' && !(hex(s, i + 1) && hex(s, i + 2))) {
                sb.append("%25");
                continue;
            }
            if (urlSafe(c)) {
                sb.append(c);
                continue;
            }
            int cp = s.codePointAt(i);
            if (Character.isSurrogate(c) && Character.charCount(cp) == 1) cp = 0xFFFD;
            for (byte x : new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8))
                sb.append('%').append(String.format("%02X", x & 0xff));
            if (Character.charCount(cp) == 2) i++;
        }
        return sb.toString();
    }

    private static boolean urlSafe(char c) {
        return c == 0x21
                || c == 0x25
                || (c >= 0x26 && c <= 0x3B)
                || c == 0x3D
                || (c >= 0x3F && c <= 0x5B)
                || c == 0x5D
                || c == 0x5F
                || (c >= 0x61 && c <= 0x7A)
                || c == 0x7E;
    }

    private static boolean hex(String s, int i) {
        if (i >= s.length()) return false;
        char c = s.charAt(i);
        return Character.digit(c, 16) >= 0 && c < 128;
    }
}

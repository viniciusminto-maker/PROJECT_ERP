package com.projecterp.ponto.components.http;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.auth.VersionDTO;
import com.projecterp.ponto.services.health.HealthService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;

/*
 * What the browser sees from the HTTP plumbing of the API, pinned through the whole filter chain: the web panel files
 * (dist/<PANEL_ENV>: Content-Type, Cache-Control per type, weak ETag W/"size-mtime", Last-Modified, 304, 412, Range
 * 206/416, HEAD, folder redirect, dotfiles, the final 404 page; no fallback to index.html, the panel routes by "#")
 * and the ETag/304 of the JSON answers under /api.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PanelHttpWebTest {
    private static final DateTimeFormatter HTTP_DATE =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US);

    @TempDir
    static Path temp;

    static Path dist;

    @Autowired
    MockMvc mvc;

    @Autowired
    PanelFiles panelFiles;

    @MockitoBean
    HealthService healthService;

    private static final byte[] PNG = new byte[100];

    @BeforeAll
    static void files() throws Exception {
        for (int i = 0; i < PNG.length; i++) PNG[i] = (byte) i;
        dist = Files.createDirectories(temp.resolve("dist").resolve("teste"));
        Files.writeString(dist.resolve("index.html"), "<html>painel</html>");
        Files.createDirectories(dist.resolve("assets"));
        Files.writeString(dist.resolve("assets/app.js"), "console.log(1)");
        Files.writeString(dist.resolve("assets/style.css"), "body{}");
        Files.writeString(dist.resolve("assets/data.json"), "{\"a\":1}");
        Files.write(dist.resolve("assets/logo.png"), PNG);
        Files.write(dist.resolve("assets/font.woff2"), PNG);
        Files.write(dist.resolve("assets/blob.zzqx"), PNG);
        Files.writeString(dist.resolve("a b.txt"), "com espaço");
        Files.createDirectories(dist.resolve("sub"));
        Files.writeString(dist.resolve("sub/index.html"), "<html>sub</html>");
        Files.writeString(dist.resolve(".env"), "SEGREDO=1");
        Files.writeString(temp.resolve("dist").resolve("secret.txt"), "fora da pasta");
    }

    @BeforeEach
    void panelFolder() {
        panelFiles.useRoot(dist);
    }

    @AfterAll
    static void restore(@Autowired PanelFiles panelFiles) {
        panelFiles.useRoot(null);
    }

    private static String etag(String file) throws Exception {
        BasicFileAttributes at = Files.readAttributes(dist.resolve(file), BasicFileAttributes.class);
        Instant m = at.lastModifiedTime().toInstant();
        long mtime = Math.round(m.getEpochSecond() * 1000.0 + m.getNano() / 1e6);
        return "W/\"" + Long.toHexString(at.size()) + "-" + Long.toHexString(mtime) + "\"";
    }

    private static String lastModified(String file) throws Exception {
        Instant m = Files.getLastModifiedTime(dist.resolve(file)).toInstant();
        return HTTP_DATE.format(ZonedDateTime.ofInstant(Instant.ofEpochSecond(m.getEpochSecond()), ZoneOffset.UTC));
    }

    private static ResultMatcher type(String type) {
        return result -> {
            String actual = result.getResponse().getContentType();
            assertNotNull(actual, "Content-Type");
            assertEquals(MediaType.parseMediaType(type), MediaType.parseMediaType(actual), actual);
        };
    }

    private static ResultMatcher finalPage() {
        return result -> {
            header().string("Content-Security-Policy", "default-src 'none'").match(result);
            header().string("X-Content-Type-Options", "nosniff").match(result);
            header().string("X-Frame-Options", "SAMEORIGIN").match(result);
            type("text/html; charset=utf-8").match(result);
        };
    }

    /* ---------------- panel files: 200, types and headers ---------------- */

    @Test
    void rootServesIndexHtmlWithItsHeaders() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(type("text/html; charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("ETag", etag("index.html")))
                .andExpect(header().string("Last-Modified", lastModified("index.html")))
                .andExpect(header().string("Accept-Ranges", "bytes"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().doesNotExist("Content-Security-Policy"))
                .andExpect(content().string("<html>painel</html>"));
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", etag("index.html")))
                .andExpect(content().string("<html>painel</html>"));
    }

    @Test
    void typeAndCachePerFile() throws Exception {
        mvc.perform(get("/assets/app.js"))
                .andExpect(status().isOk())
                .andExpect(type("application/javascript; charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(content().string("console.log(1)"));
        mvc.perform(get("/assets/style.css"))
                .andExpect(type("text/css; charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-cache"));
        mvc.perform(get("/assets/data.json"))
                .andExpect(type("application/json; charset=UTF-8"))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("ETag", etag("assets/data.json")));
        mvc.perform(get("/assets/logo.png"))
                .andExpect(status().isOk())
                .andExpect(type("image/png"))
                .andExpect(header().string("Cache-Control", "public, max-age=0"))
                .andExpect(header().string("Content-Length", "100"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/assets/font.woff2"))
                .andExpect(type("font/woff2"))
                .andExpect(header().string("Cache-Control", "public, max-age=0"));
        mvc.perform(get("/assets/blob.zzqx")).andExpect(type("application/octet-stream"));
        mvc.perform(get(java.net.URI.create("/a%20b.txt")))
                .andExpect(status().isOk())
                .andExpect(content().bytes("com espaço".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void headHasTheHeadersAndNoBody() throws Exception {
        mvc.perform(head("/assets/logo.png"))
                .andExpect(status().isOk())
                .andExpect(type("image/png"))
                .andExpect(header().string("Content-Length", "100"))
                .andExpect(header().string("ETag", etag("assets/logo.png")))
                .andExpect(content().bytes(new byte[0]));
        mvc.perform(head("/nothing.js"))
                .andExpect(status().isNotFound())
                .andExpect(content().bytes(new byte[0]));
    }

    /* ---------------- conditional requests ---------------- */

    @Test
    void ifNoneMatchAndIfModifiedSinceAnswer304() throws Exception {
        String etag = etag("assets/app.js");
        MvcResult r = mvc.perform(get("/assets/app.js").header("If-None-Match", etag))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", etag))
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andExpect(header().string("Last-Modified", lastModified("assets/app.js")))
                .andReturn();
        assertEquals(0, r.getResponse().getContentAsByteArray().length);
        // the strong form of the same tag and the list form match too (weak comparison)
        mvc.perform(get("/assets/app.js").header("If-None-Match", etag.substring(2)))
                .andExpect(status().isNotModified());
        mvc.perform(get("/assets/app.js").header("If-None-Match", "W/\"x\", " + etag))
                .andExpect(status().isNotModified());
        mvc.perform(get("/assets/app.js").header("If-None-Match", "*")).andExpect(status().isNotModified());
        mvc.perform(head("/assets/app.js").header("If-None-Match", etag)).andExpect(status().isNotModified());
        mvc.perform(get("/assets/app.js").header("If-None-Match", "W/\"outro\""))
                .andExpect(status().isOk());
        mvc.perform(get("/assets/logo.png").header("If-Modified-Since", lastModified("assets/logo.png")))
                .andExpect(status().isNotModified())
                .andExpect(header().string("Cache-Control", "public, max-age=0"));
        mvc.perform(get("/assets/logo.png").header("If-Modified-Since", "Mon, 01 Jan 2001 00:00:00 GMT"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG));
    }

    @Test
    void noCacheRequestAlwaysGetsTheFile() throws Exception {
        mvc.perform(get("/assets/app.js")
                        .header("If-None-Match", etag("assets/app.js"))
                        .header("Cache-Control", "no-cache"))
                .andExpect(status().isOk())
                .andExpect(content().string("console.log(1)"));
    }

    @Test
    void failedPreconditionsAnswer412() throws Exception {
        mvc.perform(get("/assets/app.js").header("If-Match", "W/\"outro\""))
                .andExpect(status().isPreconditionFailed())
                .andExpect(finalPage())
                .andExpect(content().string(containsString("Precondition Failed")));
        mvc.perform(get("/assets/app.js").header("If-Match", etag("assets/app.js")))
                .andExpect(status().isOk());
        mvc.perform(get("/assets/app.js").header("If-Unmodified-Since", "Mon, 01 Jan 2001 00:00:00 GMT"))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(get("/assets/app.js").header("If-Unmodified-Since", lastModified("assets/app.js")))
                .andExpect(status().isOk());
    }

    /* ---------------- Range ---------------- */

    @Test
    void singleRangeAnswers206() throws Exception {
        byte[] first = java.util.Arrays.copyOfRange(PNG, 0, 10);
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=0-9"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 0-9/100"))
                .andExpect(header().string("Content-Length", "10"))
                .andExpect(header().string("ETag", etag("assets/logo.png")))
                .andExpect(type("image/png"))
                .andExpect(content().bytes(first));
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=-5"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 95-99/100"))
                .andExpect(content().bytes(java.util.Arrays.copyOfRange(PNG, 95, 100)));
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=90-500"))
                .andExpect(status().isPartialContent())
                .andExpect(header().string("Content-Range", "bytes 90-99/100"));
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=0-9").header("If-Range", etag("assets/logo.png")))
                .andExpect(status().isPartialContent());
    }

    @Test
    void unsatisfiableRangeAnswers416() throws Exception {
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=1000-"))
                .andExpect(status().isRequestedRangeNotSatisfiable())
                .andExpect(header().string("Content-Range", "bytes */100"))
                .andExpect(finalPage())
                .andExpect(content().string(containsString("Range Not Satisfiable")));
    }

    @Test
    void rangesTheFileServerIgnoresGetTheWholeFile() throws Exception {
        // another unit, a stale If-Range and several disjoint ranges: 200 with the whole file
        mvc.perform(get("/assets/logo.png").header("Range", "items=0-9"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=0-9").header("If-Range", "W/\"velho\""))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Content-Range"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/assets/logo.png").header("Range", "bytes=0-1,50-60"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(PNG));
    }

    /* ---------------- folders, dotfiles, the final 404 ---------------- */

    @Test
    void folderWithoutSlashRedirectsAndWithSlashServesItsIndex() throws Exception {
        mvc.perform(get("/sub?x=1"))
                .andExpect(status().isMovedPermanently())
                .andExpect(header().string("Location", "/sub/?x=1"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'none'"));
        mvc.perform(get("/sub/"))
                .andExpect(status().isOk())
                .andExpect(type("text/html; charset=UTF-8"))
                .andExpect(content().string("<html>sub</html>"));
        mvc.perform(get("/assets/")).andExpect(status().isNotFound()).andExpect(finalPage());
    }

    @Test
    void dotfilesAndPathsOutsideThePanelAre404() throws Exception {
        mvc.perform(get("/.env"))
                .andExpect(status().isNotFound())
                .andExpect(finalPage())
                .andExpect(content().string(containsString("Cannot GET /.env")));
        // ".." and its encoded forms never reach the panel: the Spring Security firewall answers 400 first
        mvc.perform(get(java.net.URI.create("/%2e%2e/secret.txt"))).andExpect(status().isBadRequest());
        mvc.perform(get(java.net.URI.create("/..%2Fsecret.txt"))).andExpect(status().isBadRequest());
        mvc.perform(get(java.net.URI.create("/assets/../../secret.txt"))).andExpect(status().isBadRequest());
    }

    @Test
    void unknownPathIsTheFinal404PageNotIndexHtml() throws Exception {
        // the panel routes by "#" (createHashRouter): no fallback of unknown paths to index.html
        mvc.perform(get("/persons/12"))
                .andExpect(status().isNotFound())
                .andExpect(finalPage())
                .andExpect(content().string(startsWith("<!DOCTYPE html>")))
                .andExpect(content().string(containsString("<pre>Cannot GET /persons/12</pre>")));
        mvc.perform(post("/index.html"))
                .andExpect(status().isNotFound())
                .andExpect(finalPage())
                .andExpect(content().string(containsString("Cannot POST /index.html")));
    }

    /* ---------------- ETag of the JSON answers under /api ---------------- */

    @Test
    void apiJsonGetsTheLegacyEtagAnd304() throws Exception {
        when(healthService.version()).thenReturn(new VersionDTO("2.0", 1L));
        MvcResult first = mvc.perform(get("/api/version"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "private, no-cache"))
                .andReturn();
        byte[] body = first.getResponse().getContentAsByteArray();
        String hash = com.projecterp.ponto.utils.HashUtils.sha256Base64(body).substring(0, 27);
        String etag = "W/\"" + Integer.toHexString(body.length) + "-" + hash + "\"";
        assertEquals(etag, first.getResponse().getHeader("ETag"));
        MvcResult cached = mvc.perform(get("/api/version").header("If-None-Match", etag))
                .andExpect(status().isNotModified())
                .andExpect(header().string("ETag", etag))
                .andReturn();
        assertEquals(0, cached.getResponse().getContentAsByteArray().length);
        mvc.perform(get("/api/version").header("If-None-Match", etag.substring(2)))
                .andExpect(status().isNotModified());
        mvc.perform(head("/api/version").header("If-None-Match", etag)).andExpect(status().isNotModified());
        mvc.perform(get("/api/version").header("If-None-Match", etag).header("Cache-Control", "no-cache"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", etag));
        mvc.perform(get("/api/version").header("If-None-Match", "W/\"outro\""))
                .andExpect(status().isOk())
                .andExpect(content().bytes(body));
    }

    @Test
    void apiErrorsHaveNoEtag() throws Exception {
        mvc.perform(get("/api/nothingHere"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("ETag"));
        // the panel files keep their own tag (no second ETag from the /api filter)
        mvc.perform(get("/assets/data.json")).andExpect(header().stringValues("ETag", etag("assets/data.json")));
    }
}

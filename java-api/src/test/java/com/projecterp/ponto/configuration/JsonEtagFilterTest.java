package com.projecterp.ponto.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.servlet.FilterChain;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class JsonEtagFilterTest {
    private static final byte[] BODY = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);

    private static FilterChain json(int status) {
        return (req, res) -> {
            var http = (jakarta.servlet.http.HttpServletResponse) res;
            http.setStatus(status);
            http.setContentType("application/json");
            http.getOutputStream().write(BODY);
        };
    }

    @Test
    void jsonGetGetsTheLegacyEtag() throws Exception {
        var response = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(new MockHttpServletRequest("GET", "/api/x"), response, json(200));
        assertEquals(JsonEtagFilter.etag(BODY), response.getHeader("ETag"));
        assertEquals(200, response.getStatus());
        assertEquals("{\"ok\":true}", response.getContentAsString());
    }

    @Test
    void matchingIfNoneMatchAnswers304WithoutBody() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/x");
        request.addHeader("If-None-Match", JsonEtagFilter.etag(BODY));
        var response = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(request, response, json(200));
        assertEquals(304, response.getStatus());
        assertEquals(0, response.getContentAsByteArray().length);
    }

    @Test
    void noCacheRequestAndPostNeverGet304() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/x");
        request.addHeader("If-None-Match", JsonEtagFilter.etag(BODY));
        request.addHeader("Cache-Control", "no-cache");
        var response = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(request, response, json(200));
        assertEquals(200, response.getStatus());

        var post = new MockHttpServletRequest("POST", "/api/x");
        post.addHeader("If-None-Match", JsonEtagFilter.etag(BODY));
        var postResponse = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(post, postResponse, json(200));
        assertEquals(200, postResponse.getStatus());
    }

    @Test
    void errorsAndBinaryHaveNoEtag() throws Exception {
        var error = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(new MockHttpServletRequest("GET", "/api/x"), error, json(422));
        assertNull(error.getHeader("ETag"));

        var pdf = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(new MockHttpServletRequest("GET", "/api/x.pdf"), pdf, (req, res) -> {
            res.setContentType("application/pdf");
            res.getOutputStream().write(BODY);
        });
        assertNull(pdf.getHeader("ETag"));
    }

    @Test
    void panelFilesAndTheStreamedAnswerKeepTheirOwnHeaders() throws Exception {
        // the panel answers with its own W/"size-mtime" (PanelFiles); this filter must not add a second ETag
        var panel = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(new MockHttpServletRequest("GET", "/assets/app.json"), panel, (req, res) -> {
            var http = (jakarta.servlet.http.HttpServletResponse) res;
            http.setHeader("ETag", "W/\"b-19a\"");
            http.setContentType("application/json");
            http.getOutputStream().write(BODY);
        });
        assertEquals(List.of("W/\"b-19a\""), panel.getHeaders("ETag"));
        // the Maya streams: nothing buffered, no ETag
        var chat = new MockHttpServletResponse();
        new JsonEtagFilter().doFilter(new MockHttpServletRequest("POST", "/api/ai/chat"), chat, json(200));
        assertNull(chat.getHeader("ETag"));
    }
}

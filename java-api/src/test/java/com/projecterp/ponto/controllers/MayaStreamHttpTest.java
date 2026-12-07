package com.projecterp.ponto.controllers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.services.ai.AiChatService;
import com.projecterp.ponto.services.auth.SessionService;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/*
 * The Maya answer through the real Tomcat: the streamed answer (async request) must END, with the whole body and the
 * final chunk. The async dispatch that completes it runs the security chain again and must not cut the connection.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MayaStreamHttpTest {
    private static final String LINE = "{\"type\":\"end\",\"answer\":\"Olá\",\"actions\":[]}\n";

    @LocalServerPort
    int port;

    @MockitoBean
    SessionService sessions;

    @MockitoBean
    AiChatService chatService;

    @BeforeAll
    static void tenants() {
        // a machine without loopback sockets cannot start the real Tomcat (the CI can)
        try (java.nio.channels.Selector ignored = java.nio.channels.Selector.open()) {
            org.junit.jupiter.api.Assumptions.assumeTrue(true);
        } catch (java.io.IOException e) {
            org.junit.jupiter.api.Assumptions.abort("no loopback sockets on this machine");
        }
        TenantDatabases.init();
    }

    @Test
    void streamedAnswerEndsWithTheWholeBody() throws Exception {
        when(sessions.resolve(anyString()))
                .thenReturn(new SessionService.SessionInfo(1L, 1, "admin", "acme", true, true, false, true, null));
        AiChatService.Prepared prepared = new AiChatService.Prepared(null, List.of(), "oi", "nenhuma", "site");
        when(chatService.prepare(any(), any())).thenReturn(prepared);
        doAnswer(i -> {
                    OutputStream out = i.getArgument(1);
                    out.write(LINE.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    return null;
                })
                .when(chatService)
                .stream(eq(prepared), any());
        HttpURLConnection c = (HttpURLConnection)
                URI.create("http://127.0.0.1:" + port + "/api/ai/chat").toURL().openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setReadTimeout(10_000);
        c.setRequestProperty("Authorization", "Bearer token-de-teste");
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream o = c.getOutputStream()) {
            o.write("{\"messages\":[{\"role\":\"user\",\"content\":\"oi\"}]}".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals(200, c.getResponseCode());
        try (InputStream in = c.getInputStream()) {
            assertEquals(LINE, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
}

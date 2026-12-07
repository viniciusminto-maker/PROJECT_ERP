package com.projecterp.ponto.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiCorsTest {

    private static String check(ApiCors cors, String origin, String host, String forwardedHost) {
        MockHttpServletRequest r = new MockHttpServletRequest("GET", "/api/x");
        if (host != null) r.addHeader("host", host);
        if (forwardedHost != null) r.addHeader("x-forwarded-host", forwardedHost);
        return cors.getCorsConfiguration(r).checkOrigin(origin);
    }

    @Test
    void acceptsConfiguredLocalAndOwnAddress() {
        ApiCors cors = new ApiCors("https://painel.cliente.com.br, https://outro.com");
        assertEquals("https://painel.cliente.com.br", check(cors, "https://painel.cliente.com.br", "api:3000", null));
        assertEquals("http://localhost:5173", check(cors, "http://localhost:5173", "api:3000", null));
        assertEquals("http://192.168.0.10:5173", check(cors, "http://192.168.0.10:5173", "api:3000", null));
        assertEquals("capacitor://localhost", check(cors, "capacitor://localhost", "api:3000", null));
        // the panel behind the proxy: Origin is the public address, X-Forwarded-Host says it is the same
        assertEquals(
                "https://exemplo.com.br",
                check(cors, "https://exemplo.com.br", "127.0.0.1:3000", "exemplo.com.br"));
        assertEquals("http://servidor:3000", check(cors, "http://servidor:3000", "servidor:3000", null));
    }

    @Test
    void refusesEverythingElse() {
        ApiCors cors = new ApiCors("");
        assertNull(check(cors, "https://evil.example.com", "api:3000", null));
        assertNull(check(cors, "http://intranet-evil", "api:3000", null));
        assertNull(check(cors, "http://192.168.0.10.evil.com", "api:3000", null));
        assertNull(check(cors, "http://localhost.evil.com", "api:3000", null));
        assertNull(check(cors, "null", "api:3000", null));
    }

    @Test
    void starAcceptsAnyWithoutCredentials() {
        ApiCors cors = new ApiCors("*");
        assertEquals("https://x.com", check(cors, "https://x.com", "api:3000", null));
        MockHttpServletRequest r = new MockHttpServletRequest();
        assertFalse(Boolean.TRUE.equals(cors.getCorsConfiguration(r).getAllowCredentials()));
    }
}

package com.projecterp.ponto.configuration;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class JsonLogTest {
    private static String[] lines(String level, String... input) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        PrintStream p = new PrintStream(
                new JsonLog(new PrintStream(b, true, StandardCharsets.UTF_8), level), true, StandardCharsets.UTF_8);
        for (String s : input) p.println(s);
        return b.toString(StandardCharsets.UTF_8).split("\\R");
    }

    @Test
    void sourceLevelAndEscape() {
        String[] l = lines("erro", "2026-10-20T10:00:00Z [login] falha joao 10.0.0.1", "[maya] disse \"oi\"\tok", "");
        assertTrue(l.length == 2);
        assertTrue(
                l[0].matches(
                        "\\{\"ts\":\"[^\"]+\",\"nivel\":\"erro\",\"origem\":\"login\",\"msg\":\"2026-10-20T10:00:00Z \\[login\\] falha joao 10\\.0\\.0\\.1\"}"),
                l[0]);
        assertTrue(l[1].contains("\"origem\":\"maya\"") && l[1].contains("disse \\\"oi\\\"\\tok"), l[1]);
    }

    @Test
    void springLevel() {
        String[] l = lines("info", "2026-10-20T21:44:11.123-03:00  WARN 123 --- [main] o.s.b.Teste : cuidado");
        assertTrue(l[0].contains("\"nivel\":\"aviso\""), l[0]);
    }
}

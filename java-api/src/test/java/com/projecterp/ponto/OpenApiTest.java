package com.projecterp.ponto;

import static org.junit.jupiter.api.Assertions.*;

import com.projecterp.ponto.tools.OpenApiGenerator;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** o contrato publicado (src/test/resources/openapi.yaml) é o das rotas do código: rota nova sem atualizar o contrato quebra o build */
class OpenApiTest {
    @Test
    void contractMatchesRoutes() throws Exception {
        Path f = Path.of("src", "test", "resources", "openapi.yaml");
        assertTrue(
                Files.exists(f), "falta src/test/resources/openapi.yaml: rode ./mvnw test-compile exec:java@openapi");
        String expected = OpenApiGenerator.current();
        String current = Files.readString(f, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertEquals(
                expected,
                current,
                "openapi.yaml desatualizado: rode ./mvnw test-compile exec:java@openapi e commite junto");
    }
}

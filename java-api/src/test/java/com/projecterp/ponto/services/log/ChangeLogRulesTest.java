package com.projecterp.ponto.services.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The rules of the change log: what is logged, module/action, the person, only what changed, no secrets. */
class ChangeLogRulesTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void onlySuccessfulWritesOutsideTheExcludedRoutes() {
        assertTrue(ChangeLogRules.logged("POST", "/api/persons", 201));
        assertFalse(ChangeLogRules.logged("GET", "/api/persons", 200));
        assertFalse(ChangeLogRules.logged("POST", "/api/persons", 422));
        assertFalse(ChangeLogRules.logged("POST", "/api/ai/chat", 200));
        assertFalse(ChangeLogRules.logged("POST", "/api/sync/punches", 200));
        assertFalse(ChangeLogRules.logged("POST", "/api/log", 200));
    }

    @Test
    void moduleAndActionKeepTheStoredNames() {
        assertEquals("API_CADASTRO", ChangeLogRules.module("/api/registrations/companies/3"));
        assertEquals("API_PLANILHAS", ChangeLogRules.module("/api/spreadsheets/persons/import"));
        assertEquals("API_EPI", ChangeLogRules.module("/api/ppe/movements/3/cancel"));
        assertEquals("IMPORTAR", ChangeLogRules.action("POST", "/api/spreadsheets/persons/import"));
        assertEquals("CANCELAR", ChangeLogRules.action("POST", "/api/ppe/movements/3/cancel"));
        assertEquals("ALTERAR", ChangeLogRules.action("PUT", "/api/persons/3"));
        assertEquals("EXCLUIR", ChangeLogRules.action("DELETE", "/api/persons/3"));
        assertEquals("CRIAR", ChangeLogRules.action("POST", "/api/persons"));
        assertEquals("CRIAR", ChangeLogRules.action("POST", "/api/admin/import/run"));
        assertEquals("I", ChangeLogRules.systemType("POST", "CRIAR"));
        assertEquals("U", ChangeLogRules.systemType("PUT", "ALTERAR"));
        assertEquals("C", ChangeLogRules.systemType("POST", "CANCELAR"));
    }

    @Test
    void trackedRegistrationsAndThePerson() {
        assertEquals(
                "hs_tb_01170", ChangeLogRules.tracked("PUT", "/api/persons/12").table());
        assertEquals(
                7,
                ChangeLogRules.tracked("PUT", "/api/registrations/parameters/7/simple")
                        .id());
        assertNull(ChangeLogRules.tracked("POST", "/api/persons"));
        assertEquals(12, ChangeLogRules.personOf("/api/persons/12/workday", null));
        assertEquals(5, ChangeLogRules.personOf("/api/x", JSON.readTree("{\"personId\":\"5\"}")));
        assertEquals(9, ChangeLogRules.personOf("/api/x", JSON.readTree("{\"personIds\":[9]}")));
        assertNull(ChangeLogRules.personOf("/api/x", JSON.readTree("{\"personIds\":[9,10]}")));
        assertEquals(4, ChangeLogRules.decidedSolicitation("/api/solicitations/4/approve"));
    }

    @Test
    void diffShowsOnlyWhatChangedWithDocumentsMasked() {
        Map<String, Object> before = new LinkedHashMap<>();
        before.put("ds_nome_hs_tb_01170", "ANA");
        before.put("ds_cpf_hs_tb_01170", "12345678909");
        before.put("ds_foto_hs_tb_01170", "x");
        before.put("nm_codch_hs_tb_01170", 10L);
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("ds_nome_hs_tb_01170", "ANA MARIA");
        after.put("ds_cpf_hs_tb_01170", "98765432100");
        after.put("ds_foto_hs_tb_01170", "y");
        Map<String, List<String>> d = ChangeLogRules.diff(before, after);
        assertEquals(Map.of("nome", List.of("ANA", "ANA MARIA"), "cpf", List.of("***09", "***00")), d);
        assertEquals(
                List.of("ANA", "(excluído)"), ChangeLogRules.diff(before, null).get("nome"));
    }

    @Test
    void sanitizeCutsSecretsAndMasksDocuments() {
        JsonNode s = ChangeLogRules.sanitize(
                JSON.readTree("{\"name\":\"ANA\",\"password\":\"x\",\"file\":\"AAAA\",\"cpf\":\"123.456.789-09\"}"));
        assertEquals(
                "{\"name\":\"ANA\",\"password\":\"(omitido)\",\"file\":\"(omitido)\",\"cpf\":\"***09\"}", s.toString());
    }
}

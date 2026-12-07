package com.projecterp.ponto.services.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.dtos.ai.AiDTO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The knowledge of the Maya: manual + screen maps of the SITE and of the APP (never mixed), and the AI policy lock. */
class MayaKnowledgeTest {
    private static AiKnowledgeBase base;

    @BeforeAll
    static void base() throws Exception {
        Path docs = Files.createTempDirectory("maya").resolve("docs");
        Files.createDirectories(docs);
        // the same documents the server reads (docs/ next to the API): docs/ of this repository, or ../docs in the
        // monorepo
        Path source = Files.exists(Path.of("docs", "MANUAL_DE_USO.md")) ? Path.of("docs") : Path.of("..", "docs");
        for (String f : new String[] {"MANUAL_DE_USO.md", "MAPA_DE_TELAS_SITE.md", "MAPA_DE_TELAS_APP.md"})
            Files.copy(source.resolve(f), docs.resolve(f));
        base = new AiKnowledgeBase(docs);
    }

    @Test
    void phoneQuestionGoesToApp() {
        String r = base.search("como vejo o comprovante do ponto no celular?", "site");
        assertTrue(r.startsWith("NO APP"), r.substring(0, Math.min(200, r.length())));
    }

    @Test
    void siteQuestionGoesToSite() {
        String r = base.search("como cadastro um horário novo no site?", "site");
        assertTrue(r.startsWith("NO SITE"), r.substring(0, Math.min(200, r.length())));
    }

    @Test
    void everydaySpeech() {
        assertTrue(AiKnowledgeBase.expand("onde vejo a matrícula").contains("folha"));
        assertTrue(AiKnowledgeBase.expand("ele esqueceu de bater").contains("tratamento de ponto"));
        String r = base.search("como lanço um atestado?", "site");
        assertTrue(r.toLowerCase().contains("abono"), r.substring(0, Math.min(200, r.length())));
    }

    @Test
    void vacationAndLeaveAreInPersonRecord() {
        for (String q : new String[] {
            "como cadastro férias?",
            "onde lanço as férias do funcionário",
            "como lanço um afastamento pelo INSS?",
            "como desligo um colaborador?"
        }) {
            String first = base.search(q, "site").split("\n---\n")[0];
            assertTrue(
                    first.contains("Férias, afastamentos e desligamento"),
                    q + " -> " + first.substring(0, Math.min(200, first.length())));
            assertFalse(first.contains("Programação de abonos"), q);
        }
    }

    @Test
    void menuScreensAllKnown() {
        for (String t : new String[] {
            "log-sistema", "log-api", "usuarios", "rot-manutencao", "horasaula", "epi-entrega", "documentos"
        }) assertTrue(AiPrompt.SCREENS.containsKey(t), t);
    }

    /** review of 29/10/2026: without AI_DATA=1 only the manual and the screens, locked on the server */
    @Test
    void restrictedToManualWithoutAiData() {
        Set<String> names = new HashSet<>();
        for (JsonNode f : AiPrompt.tools(false).values())
            names.add(f.path("function").path("name").asString());
        assertEquals(Set.of("buscar_manual", "abrir_tela"), names);
        ApiProperties properties = mock(ApiProperties.class);
        when(properties.ai()).thenReturn(new ApiProperties.Ai(true, "m", 120, "http://localhost:11434", true, false));
        AiToolExecutor executor = new AiToolExecutor(
                properties,
                base,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                JsonMapper.builder().build());
        AiToolExecutor.Conversation c = new AiToolExecutor.Conversation(null, "site", "", new ArrayList<>());
        for (String n : List.of(
                "consultar",
                "ponto_da_pessoa",
                "epi_da_pessoa",
                "movimentos_epi",
                "painel_epi",
                "propor_acao",
                "cancelar_movimento",
                "recalcular_ponto",
                "buscar_pessoa")) assertTrue(executor.execute(n, null, c).contains("não está disponível"), n);
        assertTrue(executor.execute(
                        "abrir_tela",
                        JsonMapper.builder().build().createObjectNode().put("tela", "pessoas"),
                        c)
                .contains("Cadastro de pessoas"));
        AiDTO.Action opened = c.actions().getFirst();
        assertEquals("navigate", opened.type());
        assertEquals("pessoas", opened.screen());
    }

    @Test
    void auditMasksPersonalDocuments() {
        assertEquals("cpf ***09 e fone ***21", AiTexts.mask("cpf 123.456.789-09 e fone (16) 99999-4321"));
        assertEquals("dia 01/10/2026 às 08:00", AiTexts.mask("dia 01/10/2026 às 08:00"));
    }

    @Test
    void sensitiveFieldsNeverGoToTheModel() {
        JsonMapper json = JsonMapper.builder().build();
        JsonNode cleaned =
                AiTexts.clean(json.readTree("{\"name\":\"ANA\",\"cpf\":\"1\",\"photo\":\"x\",\"empty\":\"\"}"));
        assertEquals("{\"name\":\"ANA\"}", cleaned.toString());
    }

    @Test
    void callWrittenInTheTextBecomesACall() {
        List<JsonNode> calls = AiPrompt.callsInText("vou ver: movimentos_epi(status=\"PENDENTE\", id=12)");
        assertEquals(1, calls.size());
        assertEquals(
                "movimentos_epi", calls.get(0).path("function").path("name").asString());
        assertEquals(
                "PENDENTE",
                calls.get(0).path("function").path("arguments").path("status").asString());
        assertEquals(
                12, calls.get(0).path("function").path("arguments").path("id").asInt());
        assertEquals("Pronto", AiPrompt.cleanAnswer("Pronto movimentos_epi(status=\"X\") (id=4)"));
    }

    /** the pk the model gives is read as before: a whole positive number, also as text */
    @Test
    void personIdAsBefore() {
        JsonMapper json = JsonMapper.builder().build();
        assertEquals(12, AiToolExecutor.personId(json.readTree("\"12\"")));
        assertEquals(12, AiToolExecutor.personId(json.readTree("12.0")));
        assertEquals(null, AiToolExecutor.personId(json.readTree("\"x\"")));
        assertEquals(null, AiToolExecutor.personId(json.readTree("0")));
    }
}

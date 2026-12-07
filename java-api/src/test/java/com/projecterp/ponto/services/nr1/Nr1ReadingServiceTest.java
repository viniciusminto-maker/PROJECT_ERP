package com.projecterp.ponto.services.nr1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.nr1.Nr1DAO;
import com.projecterp.ponto.dtos.clocking.Nr1ReadingDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingInputDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsInputDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsResultDTO;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What goes into face_nr1_api.ds_json: the extras the app sends are stored as sent, as before the ml-7. */
class Nr1ReadingServiceTest {
    private final Nr1DAO dao = mock(Nr1DAO.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final Nr1ReadingService service = new Nr1ReadingService(dao, json);

    /** the bundle of the app (services/nr1.ts bundle): one sample = stability null, frame = {titulo, detalhe} */
    private static final String APP_BUNDLE = "{\"bocaCurvaRel\":0.01,\"bocaAbertRel\":0.2,\"olhoRel\":0.08,"
            + "\"sobraRel\":0.24,\"sobRel\":0.3,\"rugaRel\":0.26,\"sorriso\":0.02,\"regua\":2,\"confianca\":0.91,"
            + "\"amostras\":1,\"sorrisoAmostras\":0,\"estabilidade\":null,\"serenidade\":80.5,"
            + "\"quadro\":{\"titulo\":\"Leitura única\",\"detalhe\":\"Ponto registrado.\"}}";

    private JsonNode storedJson() {
        ArgumentCaptor<Nr1DAO.NewReading> c = ArgumentCaptor.forClass(Nr1DAO.NewReading.class);
        verify(dao).saveReading(c.capture());
        return json.readTree(c.getValue().json());
    }

    @Test
    void punchReadingKeepsTheFrameObjectAndTheNullStability() {
        when(dao.activeForPerson(7)).thenReturn(true);
        when(dao.saveReading(any())).thenReturn(new Nr1DAO.SavedReading(1, LocalDateTime.of(2026, 11, 23, 14, 5)));
        Nr1ReadingDTO r =
                service.saveForPunch("S1", 7, LocalDateTime.of(2026, 11, 23, 14, 5), json.readTree(APP_BUNDLE), null);
        assertNotNull(r);
        JsonNode stored = storedJson();
        assertTrue(stored.get("quadro").isObject(), "the frame object is stored, not dropped");
        assertEquals("Leitura única", stored.get("quadro").get("titulo").asString());
        assertTrue(stored.get("estabilidade").isNull(), "a null stability stays null (not 0)");
        assertEquals(1, stored.get("amostras").asInt());
        assertEquals(0, stored.get("sorrisoAmostras").asInt());
        assertEquals("ponto", stored.get("fonte").asString());
        assertEquals("Leitura única", r.board().get("titulo").asString());
        assertEquals(null, r.stability());
    }

    @Test
    void falsyFrameIsNull() {
        assertEquals(null, Nr1ReadingService.truthyAsSent(json.readTree("0")));
        assertEquals(null, Nr1ReadingService.truthyAsSent(json.readTree("\"\"")));
        assertEquals(null, Nr1ReadingService.truthyAsSent(json.readTree("false")));
        assertEquals(null, Nr1ReadingService.truthyAsSent(json.readTree("null")));
        assertEquals(null, Nr1ReadingService.asSent(null));
        assertEquals(85.5, Nr1ReadingService.asSent(json.readTree("85.5")).asDouble());
    }

    @Test
    void appRouteAcceptsTheFrameObject() {
        when(dao.activeForPerson(7)).thenReturn(true);
        when(dao.saveReading(any())).thenReturn(new Nr1DAO.SavedReading(2, LocalDateTime.of(2026, 11, 23, 14, 5)));
        JsonNode frame = json.readTree("{\"titulo\":\"Feição neutra e estável\",\"detalhe\":\"x\"}");
        Nr1ReadingInputDTO in = new Nr1ReadingInputDTO(
                "S2",
                null,
                7,
                "2026-11-23T14:05:00-03:00",
                "app",
                2.0,
                0.01,
                0.08,
                null,
                0.24,
                0.3,
                0.2,
                0.02,
                0.26,
                null,
                0.9,
                null,
                75.0,
                3.0,
                1.0,
                frame);
        Nr1ReadingsResultDTO out = service.save(new Nr1ReadingsInputDTO(List.of(in), null));
        assertTrue(out.items().get("S2").saved());
        JsonNode stored = storedJson();
        assertEquals(
                "Feição neutra e estável", stored.get("quadro").get("titulo").asString());
        assertEquals(75.0, stored.get("estabilidade").asDouble());
    }

    @Test
    void punchTimeIsTheSameSaoPauloHour() {
        LocalDateTime expected = LocalDateTime.of(2026, 11, 23, 14, 5);
        assertEquals(expected, Nr1ReadingService.punchTime("2026-11-23T14:05:00-03:00"));
        assertEquals(expected, Nr1ReadingService.punchTime("2026-11-23T17:05:00Z"));
        assertEquals(expected, Nr1ReadingService.punchTime("2026-11-23T14:05:00"));
        assertEquals(expected, Nr1ReadingService.punchTime("2026-11-23 14:05:00"));
    }
}

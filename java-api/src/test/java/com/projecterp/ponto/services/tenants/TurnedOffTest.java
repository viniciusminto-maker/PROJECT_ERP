package com.projecterp.ponto.services.tenants;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** the suspension record reads the rows written before it (Portuguese keys) and writes English keys */
class TurnedOffTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void readsTheOldRows() {
        TurnedOff old =
                json.readValue("{\"usuarios\":[\"ana\",\"bia\"],\"aparelhos\":[3,7],\"tenant\":true}", TurnedOff.class);
        assertEquals(List.of("ana", "bia"), old.users());
        assertEquals(List.of(3, 7), old.devices());
        assertTrue(old.tenant());
        TurnedOff empty = json.readValue("{\"usuarios\":[],\"aparelhos\":[],\"tenant\":false}", TurnedOff.class);
        assertEquals(TurnedOff.NOTHING, empty);
    }

    @Test
    void writesAndReadsTheNewShape() {
        String written = json.writeValueAsString(new TurnedOff(List.of("ana"), List.of(5), true));
        assertEquals("{\"users\":[\"ana\"],\"devices\":[5],\"tenant\":true}", written);
        assertEquals(new TurnedOff(List.of("ana"), List.of(5), true), json.readValue(written, TurnedOff.class));
    }
}

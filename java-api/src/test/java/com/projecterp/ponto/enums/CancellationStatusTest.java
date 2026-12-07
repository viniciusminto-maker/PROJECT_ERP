package com.projecterp.ponto.enums;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** bases_cancelamento_api.ds_situacao: every code already stored (by the API, the retention script or by hand) is read. */
class CancellationStatusTest {

    @Test
    void everyStoredCodeIsRead() {
        Map<String, String> stored = Map.of(
                "pendente", "pending",
                "offline", "offline",
                "encerrado", "closed",
                "restaurado", "restored",
                "erro", "error",
                "desfeito", "undone",
                "ativado", "activated");
        stored.forEach((code, value) -> {
            CancellationStatus s = CancellationStatus.fromStored(code);
            assertNotNull(s, code);
            assertEquals(value, s.value(), code);
            assertEquals(code, s.storedCode(), "the stored code stays the legacy one");
        });
    }

    @Test
    void onlyUndoneAndActivatedAreOnTheAir() {
        // same as before: only "desfeito"/"ativado" may be cancelled again; the others may be activated
        assertTrue(CancellationStatus.ON_AIR.contains(CancellationStatus.fromStored("desfeito")));
        assertTrue(CancellationStatus.ON_AIR.contains(CancellationStatus.fromStored("ativado")));
        for (String code : new String[] {"pendente", "offline", "encerrado", "restaurado", "erro"})
            assertFalse(CancellationStatus.ON_AIR.contains(CancellationStatus.fromStored(code)), code);
        assertEquals("pendente", CancellationStatus.PENDING.storedCode());
        assertEquals("offline", CancellationStatus.OFFLINE.storedCode());
        assertEquals("ativado", CancellationStatus.ACTIVATED.storedCode());
    }
}

package com.projecterp.ponto.services.ppe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ReplacementDateTest {
    @Test
    void farFutureReplacementIsADateNotOverdue() {
        LocalDate far = PpeQueryService.replacementDate("+29405-11-11");
        assertEquals(29405, far.getYear());
        assertTrue(far.isAfter(LocalDate.of(2026, 11, 23)));
        assertEquals(LocalDate.of(2026, 11, 20), PpeQueryService.replacementDate("2026-11-20"));
        assertNull(PpeQueryService.replacementDate(""));
        assertNull(PpeQueryService.replacementDate("x"));
    }
}

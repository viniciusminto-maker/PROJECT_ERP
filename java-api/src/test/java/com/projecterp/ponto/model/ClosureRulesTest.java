package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The closure rules (period chosen, log lines, natural period, balances) of the legacy fechamento, pure Java. */
class ClosureRulesTest {
    private static final LocalDate OPEN_START = LocalDate.of(2026, 10, 1);
    private static final LocalDate OPEN_END = LocalDate.of(2026, 10, 31);

    @Test
    void chosenPeriodSkipsOrRedoesDays() {
        var same = ClosureRules.chosen(OPEN_START, OPEN_END, null, null);
        assertEquals(OPEN_START, same.start());
        assertNull(same.skip());
        assertNull(same.redo());
        var skip = ClosureRules.chosen(OPEN_START, OPEN_END, LocalDate.of(2026, 10, 11), null);
        assertEquals(new ClosureRules.Gap(OPEN_START, LocalDate.of(2026, 10, 10), 10), skip.skip());
        var redo = ClosureRules.chosen(OPEN_START, OPEN_END, LocalDate.of(2026, 9, 21), null);
        assertEquals(new ClosureRules.Gap(LocalDate.of(2026, 9, 21), LocalDate.of(2026, 9, 30), 10), redo.redo());
    }

    @Test
    void chosenPeriodErrorsKeepTheTexts() {
        assertEquals("A data inicial não pode ser maior que a final.", ClosureRules.chosenError(OPEN_END, OPEN_START));
        assertEquals(
                "Período muito grande: use até 13 meses.",
                ClosureRules.chosenError(OPEN_START, OPEN_START.plusDays(401)));
        assertNull(ClosureRules.chosenError(OPEN_START, OPEN_START.plusDays(400)));
    }

    @Test
    void logLineOfTheCompanyIsParsed() {
        LocalDateTime at = LocalDateTime.of(2026, 11, 2, 9, 0);
        var e = ClosureRules.parseLog(
                "FECHAMENTO EMPRESA X 01/10/2026 A 31/10/2026; NOVO PERIODO 01/11/2026 A 30/11/2026; QUITACAO BH"
                        + " POSITIVO; 0 ERRO(S)",
                at,
                "EMPRESA X");
        assertEquals(OPEN_START, e.start());
        assertEquals(OPEN_END, e.end());
        assertEquals(LocalDate.of(2026, 11, 1), e.newStart());
        assertTrue(e.settled());
        assertEquals(at, e.at());
        assertNull(ClosureRules.parseLog(
                "FECHAMENTO OUTRA 01/10/2026 A 31/10/2026; NOVO PERIODO 01/11/2026 A 30/11/2026; 0 ERRO(S)",
                at,
                "EMPRESA X"));
        assertNull(ClosureRules.parseLog("ALTERACAO DE PERIODO EMPRESA X", at, "EMPRESA X"));
    }

    @Test
    void naturalPeriodIsTheFurthestReached() {
        var l1 = new ClosureRules.LogEntry(
                OPEN_START, OPEN_END, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), false, null);
        var nat = ClosureRules.natural(OPEN_START, OPEN_END, List.of(l1));
        assertEquals(LocalDate.of(2026, 11, 1), nat.start());
        var none = ClosureRules.natural(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), List.of(l1));
        assertEquals(LocalDate.of(2026, 12, 1), none.start());
    }

    @Test
    void balancesAndMode() {
        assertEquals(90, ClosureRules.minutes(" 01:30 "));
        assertEquals(-605, ClosureRules.minutes("-10:05"));
        assertEquals(0, ClosureRules.minutes("abc"));
        assertEquals(7, ClosureRules.mode(Arrays.asList(null, 7, 3, 7, 0, 3)));
        assertEquals(3, ClosureRules.mode(Arrays.asList(3, 7)));
        assertNull(ClosureRules.mode(Arrays.asList(null, 0)));
        assertFalse(ClosureRules.minutes("1:5") != 0);
    }
}

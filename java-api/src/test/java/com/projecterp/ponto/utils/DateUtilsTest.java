package com.projecterp.ponto.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** The date parsers that replaced the copies in the services (review item 26). */
class DateUtilsTest {
    @Test
    void parseIsoIsStrict() {
        assertEquals(LocalDate.of(2026, 2, 28), DateUtils.parseIsoOrNull("2026-02-28"));
        assertNull(DateUtils.parseIsoOrNull(null));
        assertNull(DateUtils.parseIsoOrNull(""));
        assertNull(DateUtils.parseIsoOrNull("2026-02-30")); // not a real day
        assertNull(DateUtils.parseIsoOrNull("2026-02-28T10:00")); // something after the date
        assertNull(DateUtils.parseIsoOrNull("2026-02-28\n"));
        assertNull(DateUtils.parseIsoOrNull(" 2026-02-28"));
        assertNull(DateUtils.parseIsoOrNull("2026-2-28"));
        assertNull(DateUtils.parseIsoOrNull("+12026-02-28")); // LocalDate.parse alone would take it
        assertNull(DateUtils.parseIsoOrNull("28/02/2026"));
        assertTrue(DateUtils.isIsoDate("2024-02-29"));
        assertFalse(DateUtils.isIsoDate("2026-02-29"));
    }

    @Test
    void parseIsoOrThrowUsesTheGivenError() {
        assertEquals(LocalDate.of(2026, 1, 2), DateUtils.parseIsoOrThrow("2026-01-02", IllegalStateException::new));
        IllegalStateException e = assertThrows(
                IllegalStateException.class, () -> DateUtils.parseIsoOrThrow("", () -> new IllegalStateException("x")));
        assertEquals("x", e.getMessage());
    }

    @Test
    void parseBrIsStrict() {
        assertEquals(LocalDate.of(2026, 11, 17), DateUtils.parseBrOrNull("17/11/2026"));
        assertNull(DateUtils.parseBrOrNull(null));
        assertNull(DateUtils.parseBrOrNull("31/11/2026"));
        assertNull(DateUtils.parseBrOrNull("1/11/2026"));
        assertNull(DateUtils.parseBrOrNull("17/11/2026 10:00"));
        assertNull(DateUtils.parseBrOrNull("2026-11-17"));
    }

    @Test
    void brDateTime() {
        assertEquals("05/01/2026 07:08:09", DateUtils.brDateTime(LocalDateTime.of(2026, 1, 5, 7, 8, 9)));
        assertEquals("", DateUtils.brDateTime(null));
    }

    @Test
    void startsWithIsoDateOnlyLooksAtTheShape() {
        assertTrue(DateUtils.startsWithIsoDate("2026-02-30T10:00"));
        assertFalse(DateUtils.startsWithIsoDate(null));
    }
}

package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.utils.DateUtils;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** The PPE helpers that were in the legacy PpeController (txt, caOnly, PREF, whenOffline...). */
class PpeRulesTest {
    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");

    @Test
    void clipTrimsAndCuts() {
        assertEquals("", PpeRules.clip(null, 5));
        assertEquals("abc", PpeRules.clip("  abc  ", 5));
        assertEquals("abcde", PpeRules.clip("abcdefgh", 5));
        assertNull(PpeRules.clipOrNull("   ", 5));
    }

    @Test
    void clipTrimsAsTheLegacyJsTrim() {
        // no-break spaces (pasted from a spreadsheet or a PDF): removed by the legacy txt(), kept by String.strip
        assertEquals("LUVA", PpeRules.clip((char) 0xA0 + "LUVA" + (char) 0xFEFF + (char) 0x2028, 40));
        assertNull(PpeRules.clipOrNull(String.valueOf((char) 0xA0), 40));
        // the separators U+001C..U+001F were kept by the legacy txt(); String.strip removes them
        assertEquals((char) 0x1F + "A", PpeRules.clip((char) 0x1F + "A ", 40));
    }

    @Test
    void geolocationRoundsAsTheLegacyToFixed() {
        assertEquals("-23.55050, -46.63330", PpeRules.geolocation(-23.5505, -46.6333));
        // the exact value of the double, half up (String.format would write -23.55001)
        assertEquals("-23.55000, 1.00001", PpeRules.geolocation(-23.550005, 1.000005));
        assertEquals("0.00000, -0.00000", PpeRules.geolocation(0.0, -0.000001));
    }

    @Test
    void storedTimesKeepWholeMillisecondsLikeTheLegacyDate() {
        var t = java.time.OffsetDateTime.parse("2026-11-23T17:05:00.123456Z");
        assertEquals(java.time.OffsetDateTime.parse("2026-11-23T17:05:00.123Z"), PpeRules.millis(t));
        assertNull(PpeRules.millis(null));
    }

    @Test
    void caNumberKeepsDigitsWithoutLeadingZeros() {
        assertEquals("12345", PpeRules.caNumber("CA 012.345"));
        assertEquals("1234567890", PpeRules.caNumber("12345678901234"));
        assertNull(PpeRules.caNumber("000"));
        assertNull(PpeRules.caNumber(null));
    }

    @Test
    void codesAndTypes() {
        assertEquals("ENT-000042", PpeRules.code("ENT", 42));
        assertTrue(DateUtils.isIsoDate("2026-02-28"));
        assertFalse(DateUtils.isIsoDate("2026-02-30"));
        assertEquals(30, PpeRules.clamp(500, 1, 30));
    }

    @Test
    void offlineMomentOnlyForDevicesWithinThirtyDaysAndNotInTheFuture() {
        Instant now = Instant.parse("2026-11-23T12:00:00Z");
        assertEquals(
                Instant.parse("2026-11-20T10:00:00Z"), PpeRules.offlineMoment("2026-11-20T10:00:00Z", true, now, SP));
        assertEquals(
                Instant.parse("2026-11-20T13:00:00Z"),
                PpeRules.offlineMoment("2026-11-20T10:00:00", true, now, SP)); // local time of the business zone
        assertNull(PpeRules.offlineMoment("2026-11-20T10:00:00Z", false, now, SP));
        assertNull(PpeRules.offlineMoment("2026-10-01T10:00:00Z", true, now, SP));
        assertNull(PpeRules.offlineMoment("2026-11-23T12:10:00Z", true, now, SP));
        assertNull(PpeRules.offlineMoment("ontem", true, now, SP));
    }

    @Test
    void termTextAndPercent() {
        assertEquals(
                "De ACME para X até Y",
                PpeRules.termText("De {EMPRESA} para {ORIGEM} até {DESTINO}", "ACME", "X", "Y"));
        assertEquals(87.3, PpeRules.similarityPercent(0.127));
        assertEquals(0.0, PpeRules.similarityPercent(1.5));
        assertEquals("80", PpeRules.percent(80.0));
        assertEquals("87.3", PpeRules.percent(87.3));
    }
}

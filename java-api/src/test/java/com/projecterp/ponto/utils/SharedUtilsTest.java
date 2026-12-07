package com.projecterp.ponto.utils;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.enums.PunchType;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * The shared utils (ml-7, review #7 items 9, 14 and 17) give the same results the old copies gave. Where the copies
 * diverged, the test pins the behavior that stayed (see the class comments of CpfUtils and DateUtils).
 */
class SharedUtilsTest {

    @Test
    void isoAndBrDates() {
        assertEquals("2026-11-17", DateUtils.iso(LocalDate.of(2026, 11, 17)));
        assertEquals("2026-01-05", DateUtils.iso(LocalDateTime.of(2026, 1, 5, 23, 59)));
        assertNull(DateUtils.iso((LocalDate) null));
        // old TenantsService format: no padding for years below 1000
        assertEquals("999-03-04", DateUtils.iso(LocalDate.of(999, 3, 4)));
        assertEquals("17/11/2026", DateUtils.br(LocalDate.of(2026, 11, 17)));
        assertEquals("", DateUtils.br(null));
        // the instant is read in America/Sao_Paulo: 02:00Z is still the day before there
        assertEquals("2026-11-16", DateUtils.iso(Instant.parse("2026-11-17T02:00:00Z")));
    }

    @Test
    void isoToBrReversesTheParts() {
        assertEquals("17/11/2026", DateUtils.isoToBr("2026-11-17"));
        assertEquals("11/2026", DateUtils.isoToBr("2026-11"));
        assertEquals("", DateUtils.isoToBr(""));
        assertEquals("", DateUtils.isoToBr(null));
        assertTrue(DateUtils.startsWithIsoDate("2026-11-17T10:00"));
        assertFalse(DateUtils.startsWithIsoDate("17/11/2026"));
    }

    @Test
    void todayIsInTheBusinessZone() {
        assertEquals(LocalDate.now(Constants.ZONE).toString(), DateUtils.today());
        assertEquals(86_400_000L, DateUtils.DAY_MS);
        assertEquals(1, DateUtils.daysBetween(LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 1)));
    }

    @Test
    void cpfValidationChecksTheDigits() {
        assertTrue(CpfUtils.isValid("529.982.247-25"));
        assertTrue(CpfUtils.isValid("52998224725"));
        assertFalse(CpfUtils.isValid("52998224724")); // wrong check digit
        assertFalse(CpfUtils.isValid("11111111111"));
        assertFalse(CpfUtils.isValid("5299822472"));
        assertFalse(CpfUtils.isValid(null));
    }

    @Test
    void cpfKeyIsNotAValidation() {
        // Saturno data with a wrong check digit still links the records of the same person
        assertTrue(CpfUtils.isUsableKey("52998224724"));
        assertTrue(CpfUtils.isUsableKey("152998224725")); // 12-digit link number: the last 11 digits
        assertFalse(CpfUtils.isUsableKey("00000000000"));
        assertFalse(CpfUtils.isUsableKey("123"));
    }

    @Test
    void cpfMask() {
        assertEquals("***.982.247-**", CpfUtils.mask("529.982.247-25"));
        assertEquals("***.982.247-**", CpfUtils.mask("152998224725"));
        assertEquals("", CpfUtils.mask("123"));
        assertEquals("", CpfUtils.mask(null));
    }

    @Test
    void sha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", HashUtils.sha256Hex("abc"));
        assertEquals(HashUtils.sha256Hex("ação"), HashUtils.sha256Hex("ação".getBytes(StandardCharsets.UTF_8)));
        assertEquals("ungWv48Bz+pBQUDeXa4iI7ADYaOWF3qctBD/YfIAFa0=", HashUtils.sha256Base64("abc".getBytes()));
    }

    @Test
    void base64LenientDecoding() {
        byte[] data = "PROJECT_ERP: base64 ?>".getBytes(StandardCharsets.UTF_8);
        String std = Base64.getEncoder().encodeToString(data);
        String url = Base64.getUrlEncoder().withoutPadding().encodeToString(data);
        assertArrayEquals(data, EncryptUtils.decodeLenient(std));
        assertArrayEquals(data, EncryptUtils.decodeLenient(url));
        assertArrayEquals(data, EncryptUtils.decodeLenient(std.substring(0, 8) + "\r\n " + std.substring(8)));
        assertArrayEquals(new byte[] {'a'}, EncryptUtils.decodeLenient("YQ==ignored"));
        assertEquals(std, EncryptUtils.encodeBase64(data));
    }

    @Test
    void punchTypes() {
        assertEquals(List.of("O", "I", "Y", "P", ">", "<"), PunchType.validCodes());
        assertEquals(PunchType.ROLLOVER_NEXT, PunchType.of(">"));
        assertFalse(PunchType.VALID.contains(PunchType.DAY_CONTROL));
        assertThrows(IllegalArgumentException.class, () -> PunchType.of("Z"));
    }

    @Test
    void constants() {
        assertEquals(128, Constants.FACE_DESCRIPTOR_SIZE);
        assertEquals(180_000L, Constants.OFFLINE_LIMIT_MS);
        assertEquals("America/Sao_Paulo", Constants.ZONE.getId());
    }
}

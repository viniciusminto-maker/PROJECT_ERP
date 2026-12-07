package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.projecterp.ponto.utils.HashUtils;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * The PPE term and inventory hashes are byte-identical to the legacy ones, so a term signed before keeps verifying and a
 * new signature of the same content gives the same hash. The expected values were computed with the legacy code itself
 * (the JavaScript-style object + stringify + sha256 of the old PpeMovementService) before it was removed.
 */
class PpeHashLegacyTest {
    private static final String TEXT = "Declaro que recebi de \"ACME\" os itens: luva\tbota\n— ação \\ ok \u0001 😀";
    private static final String LEGACY_TERM_HASH = "abec1329a94f253b437cef964075646d47a4da31900cd3900ea1efbbbed5c6d7";
    private static final String LEGACY_INVENTORY_HASH =
            "4fc289a616c6d894b2ec2d09e3ef454b2ecc595af7da2071140fffe4145e75a3";

    @Test
    void termHashMatchesTheLegacyOne() {
        Instant now = Instant.parse("2026-11-18T11:05:07.123456Z"); // the DB keeps microseconds; a JS Date keeps ms
        byte[] photo = {1, 2, 3}, item = {4, 5}, signature = {6};
        String content = LegacyHashFormat.termHashContent(
                42, "ENTREGA", 5, List.of(new int[] {7, 2}, new int[] {12, 1}), TEXT, now);
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        all.writeBytes(content.getBytes(StandardCharsets.UTF_8));
        all.writeBytes(photo);
        all.writeBytes(item);
        all.writeBytes(signature);
        assertEquals(LEGACY_TERM_HASH, HashUtils.sha256Hex(all.toByteArray()));
    }

    @Test
    void theDisposalFromEmployeeFlagEntersTheHashOnlyWhenTrue() {
        Instant now = Instant.parse("2026-11-18T11:05:07Z");
        List<int[]> items = List.<int[]>of(new int[] {7, 1});
        String legacy = LegacyHashFormat.termHashContent(9, "DESCARTE", 5, items, "texto", now);
        assertEquals(legacy, LegacyHashFormat.termHashContent(9, "DESCARTE", 5, items, "texto", now, false));
        assertEquals(
                legacy.substring(0, legacy.length() - 1) + ",\"doColaborador\":true}",
                LegacyHashFormat.termHashContent(9, "DESCARTE", 5, items, "texto", now, true));
    }

    @Test
    void inventoryHashMatchesTheLegacyOne() {
        Instant now = Instant.parse("2026-11-18T11:05:07Z");
        String content = LegacyHashFormat.inventoryHashContent(
                3, "1", List.of(new int[] {7, 3}, new int[] {9, 0}), "almoxarife", now);
        assertEquals(LEGACY_INVENTORY_HASH, HashUtils.sha256Hex(content));
    }
}

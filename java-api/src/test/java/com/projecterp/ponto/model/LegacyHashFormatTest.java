package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.projecterp.ponto.utils.HashUtils;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/*
 * Golden tests of the frozen v1 hash format of the PPE terms and inventories. Every expected value below was produced
 * by the code as it was BEFORE the format was moved to LegacyHashFormat (review item 13): a term already signed is
 * re-verified against these exact bytes forever, so none of these values may ever change. If one of them fails, the
 * change is wrong, not the test.
 */
class LegacyHashFormatTest {
    /** escapes, a lone surrogate on each side, U+2028 (kept as is), DEL (kept), emoji (kept) and every short escape */
    private static final String ODD = "a b\u0000c\u001fd\u007fe é 😀 \uD800x\uDC00 \"q\" \\ /\b\f\r\n\t";

    @Test
    void termWithEveryEscapeAndNoItems() {
        String content = LegacyHashFormat.termHashContent(
                1, "ENTREGA", 77, List.of(), ODD, Instant.parse("2026-01-02T03:04:05Z"));
        assertEquals(
                "{\"id\":1,\"tipo\":\"ENTREGA\",\"pessoa\":77,\"itens\":[],\"texto\":\"a b\\u0000c\\u001fd\u007fe é 😀"
                        + " \\ud800x\\udc00 \\\"q\\\" \\\\ /\\b\\f\\r\\n\\t\",\"agora\":\"2026-01-02T03:04:05.000Z\"}",
                content);
        assertEquals("4339479b5654ed631812f0a2d31c5ad77cd162262943d5b28f33153862cb2153", HashUtils.sha256Hex(content));
    }

    @Test
    void termWithNullTextAndMicrosecondsCutToMillis() {
        String content = LegacyHashFormat.termHashContent(
                2,
                "DEVOLUCAO",
                3,
                List.<int[]>of(new int[] {5, -1}),
                null,
                Instant.parse("2026-11-18T23:59:59.999999Z"));
        assertEquals(
                "{\"id\":2,\"tipo\":\"DEVOLUCAO\",\"pessoa\":3,\"itens\":[[5,-1]],\"texto\":null,"
                        + "\"agora\":\"2026-11-18T23:59:59.999Z\"}",
                content);
        assertEquals("fe8dc7df941c2d2452a23dcc031b81d13d1f8afc82e64d818f3364eacb55ef0f", HashUtils.sha256Hex(content));
    }

    @Test
    void disposalFromEmployeeTermWithSeveralItems() {
        String content = LegacyHashFormat.termHashContent(
                3,
                "DESCARTE",
                4,
                List.of(new int[] {1, 1}, new int[] {2, 10}, new int[] {3, 100}),
                "",
                Instant.parse("1999-12-31T23:59:59.5Z"),
                true);
        assertEquals(
                "{\"id\":3,\"tipo\":\"DESCARTE\",\"pessoa\":4,\"itens\":[[1,1],[2,10],[3,100]],\"texto\":\"\","
                        + "\"agora\":\"1999-12-31T23:59:59.500Z\",\"doColaborador\":true}",
                content);
        assertEquals("4735537a57966daf204ca6807187c679df26bcfad5fee28314996eaeb15bf1eb", HashUtils.sha256Hex(content));
    }

    @Test
    void inventoryWithQuotesBackslashAndNullUser() {
        String content = LegacyHashFormat.inventoryHashContent(
                4,
                "AL\"MOX\\1",
                List.of(new int[] {1, 0}, new int[] {2, -3}),
                null,
                Instant.parse("2026-02-28T12:00:00.000001Z"));
        assertEquals(
                "{\"id\":4,\"almox\":\"AL\\\"MOX\\\\1\",\"itens\":[{\"id\":1,\"q\":0},{\"id\":2,\"q\":-3}],\"u\":null,"
                        + "\"agora\":\"2026-02-28T12:00:00.000Z\"}",
                content);
        assertEquals("5b4abbad927c6ff45ba1ef8168398a491315be7ca4aa652170a654e3d44c3023", HashUtils.sha256Hex(content));
    }

    @Test
    void inventoryWithNoItemsAndANonAsciiUser() {
        String content = LegacyHashFormat.inventoryHashContent(
                5, "1", List.of(), "joão ", Instant.parse("2026-02-28T12:00:00.123Z"));
        assertEquals(
                "{\"id\":5,\"almox\":\"1\",\"itens\":[],\"u\":\"joão \",\"agora\":\"2026-02-28T12:00:00.123Z\"}",
                content);
        assertEquals("677ca489cbb714e8bb36ca69e9b24ee92f7d36a99dbe82ebbb46df5c22e10a35", HashUtils.sha256Hex(content));
    }

    @Test
    void timesAreUtcWithExactlyThreeDecimals() {
        assertEquals(
                "2026-11-18T14:05:07.000Z", LegacyHashFormat.isoMillis(Instant.parse("2026-11-18T11:05:07-03:00")));
        assertNull(LegacyHashFormat.isoMillis(null));
    }
}

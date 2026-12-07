package com.projecterp.ponto.services.log;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/*
 * Golden tests of the texts the change log stores (the before/after values of a field and the JSON of the system log
 * observation). The expected values were produced by the code BEFORE it moved to ChangeLogFormat (review item 13): the
 * old rows are shown next to the new ones on the log screen and compared by the filters, so these texts must not change.
 */
class ChangeLogFormatTest {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void datesAsTheLogAlwaysWroteThemInTheServerZone() {
        TimeZone zone = TimeZone.getDefault();
        Locale locale = Locale.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"));
            Locale.setDefault(Locale.forLanguageTag("pt-BR"));
            assertEquals(
                    "Mon Nov 23 2026 00:00:00 GMT-0300 (Horário de Brasília)",
                    ChangeLogFormat.value(LocalDate.of(2026, 11, 23)));
            assertEquals(
                    "Mon Jan 05 2026 07:08:09 GMT-0300 (Horário de Brasília)",
                    ChangeLogFormat.value(LocalDateTime.of(2026, 1, 5, 7, 8, 9)));
            assertEquals(
                    "Mon Nov 23 2026 10:00:00 GMT-0300 (Horário de Brasília)",
                    ChangeLogFormat.value(OffsetDateTime.parse("2026-11-23T13:00:00Z")));
        } finally {
            TimeZone.setDefault(zone);
            Locale.setDefault(locale);
        }
    }

    @Test
    void timesNumbersAndTheRest() {
        assertEquals("08:00:00", ChangeLogFormat.value(LocalTime.of(8, 0)));
        assertEquals("08:00:30", ChangeLogFormat.value(LocalTime.of(8, 0, 30)));
        assertEquals("08:00:30.5", ChangeLogFormat.value(LocalTime.of(8, 0, 30, 500_000_000)));
        assertEquals("1.5", ChangeLogFormat.value(1.5));
        assertEquals("1e-7", ChangeLogFormat.value(1e-7));
        assertEquals("3", ChangeLogFormat.value(3.0));
        assertEquals("12.500", ChangeLogFormat.value(new BigDecimal("12.500")));
        assertEquals("7", ChangeLogFormat.value(7L));
        assertEquals("true", ChangeLogFormat.value(true));
        assertEquals("x", ChangeLogFormat.value("x"));
        assertEquals("", ChangeLogFormat.value(null));
    }

    @Test
    void jsonOfARequestBody() {
        String body = "{\"s\":\"a\\u0001b\\u2028c\\\"\\\\\\n\\t\\b\\f\\r/\",\"d\":1e-7,\"e\":1.5,"
                + "\"i\":12345678901234567890,\"b\":false,\"n\":null,\"l\":[1,2.0,\"x\"],\"o\":{\"k\":3}}";
        assertEquals(
                "{\"s\":\"a\\u0001b c\\\"\\\\\\n\\t\\b\\f\\r/\",\"d\":1e-7,\"e\":1.5,\"i\":12345678901234567890,"
                        + "\"b\":false,\"n\":null,\"l\":[1,2,\"x\"],\"o\":{\"k\":3}}",
                ChangeLogFormat.json(JSON.readTree(body)));
    }

    @Test
    void jsonOfAJavaMapWritesEveryOtherValueAsText() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("n", 5);
        m.put("dt", LocalDate.of(2026, 1, 2));
        m.put("nul", null);
        m.put("list", List.of("a", 2));
        assertEquals(
                "{\"n\":\"5\",\"dt\":\"2026-01-02\",\"nul\":null,\"list\":[\"a\",\"2\"]}", ChangeLogFormat.json(m));
    }
}

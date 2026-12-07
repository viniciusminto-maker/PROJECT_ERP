package com.projecterp.ponto.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class DateTimeJsonConfigurationTest {
    private final JsonMapper mapper = JsonMapper.builder()
            .addModule(new DateTimeJsonConfiguration().offsetDateTimeModule())
            .build();

    record Item(LocalDateTime signedAt) {}

    @Test
    void writesSaoPauloOffset() {
        String json = mapper.writeValueAsString(new Item(LocalDateTime.of(2026, 11, 23, 14, 5)));
        assertEquals("{\"signedAt\":\"2026-11-23T14:05:00-03:00\"}", json);
    }

    @Test
    void readsOffsetZuluAndLocal() {
        LocalDateTime expected = LocalDateTime.of(2026, 11, 23, 14, 5);
        assertEquals(
                expected,
                mapper.readValue("{\"signedAt\":\"2026-11-23T17:05:00Z\"}", Item.class)
                        .signedAt());
        assertEquals(
                expected,
                mapper.readValue("{\"signedAt\":\"2026-11-23T14:05:00-03:00\"}", Item.class)
                        .signedAt());
        assertEquals(
                expected,
                mapper.readValue("{\"signedAt\":\"2026-11-23T14:05:00\"}", Item.class)
                        .signedAt());
    }
}

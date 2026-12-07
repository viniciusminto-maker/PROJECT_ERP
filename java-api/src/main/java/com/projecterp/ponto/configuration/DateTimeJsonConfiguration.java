package com.projecterp.ponto.configuration;

import com.projecterp.ponto.utils.Constants;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.ValueSerializer;
import tools.jackson.databind.module.SimpleModule;

/**
 * Date-times in the JSON always carry the offset. The database stores timestamps as wall-clock time of
 * America/Sao_Paulo (timestamp without time zone), so a LocalDateTime is written as that instant with its offset
 * ("2026-11-23T14:05:00-03:00"): a client in any time zone reads the same moment. On input, a value with an offset or
 * "Z" is converted to Sao Paulo wall-clock time; a value without offset is taken as Sao Paulo time, as before.
 */
@Configuration
public class DateTimeJsonConfiguration {

    @Bean
    public JacksonModule offsetDateTimeModule() {
        SimpleModule module = new SimpleModule("offset-date-time");
        module.addSerializer(LocalDateTime.class, new OffsetSerializer());
        module.addDeserializer(LocalDateTime.class, new OffsetTolerantDeserializer());
        return module;
    }

    /** wall-clock Sao Paulo time with its offset */
    public static String format(LocalDateTime value) {
        return value.atZone(Constants.ZONE).toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    /** accepts "2026-11-23T14:05:00", "...-03:00" or "...Z"; returns Sao Paulo wall-clock time */
    public static LocalDateTime parse(String text) {
        String value = text.trim();
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(Constants.ZONE).toLocalDateTime();
        } catch (DateTimeParseException withoutOffset) {
            return LocalDateTime.parse(value);
        }
    }

    static final class OffsetSerializer extends ValueSerializer<LocalDateTime> {
        @Override
        public void serialize(LocalDateTime value, JsonGenerator generator, SerializationContext context) {
            generator.writeString(format(value));
        }
    }

    static final class OffsetTolerantDeserializer extends ValueDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser parser, DeserializationContext context) {
            String text = parser.getValueAsString();
            if (text == null || text.isBlank()) return null;
            try {
                return parse(text);
            } catch (DateTimeParseException invalid) {
                return (LocalDateTime) context.handleWeirdStringValue(LocalDateTime.class, text, "invalid date-time");
            }
        }
    }
}

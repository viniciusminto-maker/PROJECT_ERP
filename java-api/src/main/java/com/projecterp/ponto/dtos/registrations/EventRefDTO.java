package com.projecterp.ponto.dtos.registrations;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * an event chosen in a field (parameter events, overtime table, hour bank rules). In: only eventId is read. Out: code
 * and description of the event (a deleted one comes with code null and "(evento excluído)"); factor only in the
 * overtime tables.
 */
public record EventRefDTO(
        Integer eventId,
        Integer code,
        String description,
        @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal factor) {

    public static EventRefDTO of(Integer eventId, Integer code, String description) {
        return new EventRefDTO(eventId, code, description, null);
    }
}

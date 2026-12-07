package com.projecterp.ponto.dtos.locations;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/** a document signed in the period with the position read from the signature and its evaluation (as in the points) */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocationSignatureDTO(
        LocalDateTime at,
        String title,
        Double lat,
        Double lng,
        Long accuracy,
        Long distance,
        Boolean outside,
        String location,
        Long radius) {}

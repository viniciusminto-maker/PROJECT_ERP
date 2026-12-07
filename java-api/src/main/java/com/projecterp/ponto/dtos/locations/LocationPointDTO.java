package com.projecterp.ponto.dtos.locations;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;

/**
 * a punch of the period with its GPS position (absent when the punch has none) and, when there is an active fence, the
 * evaluation: distance to the center of the closest fence, outside flag, its name and radius
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocationPointDTO(
        LocalDateTime at,
        String type,
        String clock,
        Double lat,
        Double lng,
        Long accuracy,
        Long distance,
        Boolean outside,
        String location,
        Long radius) {}

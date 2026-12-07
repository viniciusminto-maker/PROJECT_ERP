package com.projecterp.ponto.dtos.locations;

import java.time.LocalDateTime;

/** the last known position of an employee (GPS of a punch in the app): accuracy in meters, local date and time */
public record LastLocationDTO(Double lat, Double lng, Long accuracy, LocalDateTime at) {}

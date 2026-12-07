package com.projecterp.ponto.dtos.closure;

import java.time.LocalDate;

/** Days of the open period left without calculation by the chosen period (old pulo / refaz: de, ate, dias). */
public record SkipDTO(LocalDate from, LocalDate to, long days) {}

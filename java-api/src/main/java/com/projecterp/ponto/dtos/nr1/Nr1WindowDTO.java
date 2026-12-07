package com.projecterp.ponto.dtos.nr1;

/**
 * the reading window: "24h" = rolling window of the last hours (from/to are ISO instants), "day" = calendar days
 * (from/to "yyyy-mm-dd")
 *
 * @param readings readings in the window (monitor only; null in the person history)
 */
public record Nr1WindowDTO(String mode, Integer hours, String from, String to, Integer readings) {}

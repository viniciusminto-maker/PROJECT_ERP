package com.projecterp.ponto.dtos.auth;

/**
 * The API is up. degraded = something failed at startup or while opening a tenant (details only in the log).
 *
 * @param timestamp epoch milliseconds
 */
public record HealthDTO(String status, long timestamp, boolean degraded) {}

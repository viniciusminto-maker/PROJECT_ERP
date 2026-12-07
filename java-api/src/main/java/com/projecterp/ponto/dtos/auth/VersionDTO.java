package com.projecterp.ponto.dtos.auth;

/** version of the API contract and the server time (epoch milliseconds) */
public record VersionDTO(String api, long timestamp) {}

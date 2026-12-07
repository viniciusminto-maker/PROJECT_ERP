package com.projecterp.ponto.dtos.tenants;

/** a step of a creation: the text and when it happened (milliseconds after the start) */
public record TenantJobStepDTO(String text, long atMs) {}

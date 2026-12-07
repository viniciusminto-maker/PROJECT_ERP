package com.projecterp.ponto.enums;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Status of a background job (closure jobs and routines), as GET /api/closure/job/{id} and /api/routines/job/{id}
 * answer it: running (old rodando), ok, error (old erro). Kept in memory only, never stored.
 */
public enum JobStatus {
    RUNNING("running"),
    OK("ok"),
    ERROR("error");

    private final String value;

    JobStatus(String value) {
        this.value = value;
    }

    /** the value in the JSON */
    @JsonValue
    public String value() {
        return value;
    }
}

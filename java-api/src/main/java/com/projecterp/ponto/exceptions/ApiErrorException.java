package com.projecterp.ponto.exceptions;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** An error with its HTTP status, the message the user sees (PT-BR) and a stable code for the clients. */
@Getter
public class ApiErrorException extends RuntimeException {
    private final HttpStatus status;
    private final String code;
    private final transient Object details;

    public ApiErrorException(HttpStatus status, String message, String code) {
        this(status, message, code, null);
    }

    public ApiErrorException(HttpStatus status, String message, String code, Object details) {
        super(message);
        this.status = status;
        this.code = code;
        this.details = details;
    }
}

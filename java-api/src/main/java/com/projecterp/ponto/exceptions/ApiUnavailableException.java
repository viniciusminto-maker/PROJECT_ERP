package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** A dependency of the API (the database) is down (500); the message says only that, never the detail. */
public class ApiUnavailableException extends ApiErrorException {
    public ApiUnavailableException(String message, String code) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, message, code);
    }
}

package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** Too many attempts in a short time (429). */
public class TooManyRequestsException extends ApiErrorException {
    public TooManyRequestsException(String message, String code) {
        super(HttpStatus.TOO_MANY_REQUESTS, message, code);
    }
}

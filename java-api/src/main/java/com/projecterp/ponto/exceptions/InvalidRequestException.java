package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** A value of the request that the field validation cannot express (400; INVALID_FIELDS unless a code is given). */
public class InvalidRequestException extends ApiErrorException {
    public InvalidRequestException(String message) {
        super(HttpStatus.BAD_REQUEST, message, "INVALID_FIELDS");
    }

    public InvalidRequestException(String message, String code) {
        super(HttpStatus.BAD_REQUEST, message, code);
    }
}

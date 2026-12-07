package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** The session cannot reach this record (403: another company, IDOR check in the service). */
public class ForbiddenException extends ApiErrorException {
    public ForbiddenException(String message, String code) {
        super(HttpStatus.FORBIDDEN, message, code);
    }
}

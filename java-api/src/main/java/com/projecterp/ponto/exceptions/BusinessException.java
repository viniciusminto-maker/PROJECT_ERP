package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** A business rule refused the request (422); the message is the text the user sees (PT-BR). */
public class BusinessException extends ApiErrorException {
    public BusinessException(String message) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message, "BUSINESS_RULE");
    }

    public BusinessException(String message, String code) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message, code);
    }

    /** with details for the client (e.g. { fields: [...] } the screen highlights) */
    public BusinessException(String message, String code, Object details) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, message, code, details);
    }
}

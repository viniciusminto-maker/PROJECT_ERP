package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** The requested record does not exist in the session's tenant (404); the message is the text the user sees (PT-BR). */
public class NotFoundException extends ApiErrorException {
    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message, "NOT_FOUND");
    }
}

package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** A feature turned off on this server (503); the message is the text the user sees (PT-BR). */
public class FeatureDisabledException extends ApiErrorException {
    public FeatureDisabledException(String message, String code) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, code);
    }
}

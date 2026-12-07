package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/**
 * The change is valid but adjusts other records: the user has to confirm it (409, code CONFIRMATION_REQUIRED). The
 * details carry what would change (e.g. the workday timeline preview); the client sends the request again confirmed.
 */
public class ConfirmationRequiredException extends ApiErrorException {
    public ConfirmationRequiredException(String message, Object details) {
        super(HttpStatus.CONFLICT, message, "CONFIRMATION_REQUIRED", details);
    }
}

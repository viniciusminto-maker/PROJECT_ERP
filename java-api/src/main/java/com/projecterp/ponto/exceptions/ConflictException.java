package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/*
 * The request conflicts with the current state or with what is stored (409): an operation already running, a record
 * already waiting or changed elsewhere, a duplicated login, badge or CPF, or a step that needs a confirmation (then with
 * the details the screen shows).
 */
public class ConflictException extends ApiErrorException {
    public ConflictException(String message, String code) {
        super(HttpStatus.CONFLICT, message, code);
    }

    public ConflictException(String message, String code, Object details) {
        super(HttpStatus.CONFLICT, message, code, details);
    }
}

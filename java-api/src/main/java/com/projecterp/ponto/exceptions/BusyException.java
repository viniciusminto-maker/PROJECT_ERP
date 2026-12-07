package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** The server is busy with this kind of work right now (503, e.g. the punch queue of the tenant is full). */
public class BusyException extends ApiErrorException {
    public BusyException(String message) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, "BUSY");
    }
}

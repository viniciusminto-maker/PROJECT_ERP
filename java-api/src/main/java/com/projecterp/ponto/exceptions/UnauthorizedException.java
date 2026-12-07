package com.projecterp.ponto.exceptions;

import org.springframework.http.HttpStatus;

/** No valid credential for this operation (401): wrong password, expired session or refresh token. */
public class UnauthorizedException extends ApiErrorException {
    public UnauthorizedException(String message, String code) {
        super(HttpStatus.UNAUTHORIZED, message, code);
    }
}

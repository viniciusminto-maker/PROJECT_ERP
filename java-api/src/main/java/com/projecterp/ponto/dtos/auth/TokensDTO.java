package com.projecterp.ponto.dtos.auth;

import com.fasterxml.jackson.annotation.JsonInclude;

/** a renewed token pair; absent for the panel (cookies). expiresIn in milliseconds */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TokensDTO(String token, String refreshToken, long expiresIn) {

    public TokensDTO withoutTokens() {
        return new TokensDTO(null, null, expiresIn);
    }
}

package com.projecterp.ponto.dtos.auth;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A new session (login and tenant switch). token/refreshToken are absent for the panel (they go in HttpOnly cookies).
 *
 * @param expiresIn lifetime of the token in milliseconds
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SessionResponseDTO(
        String token,
        String refreshToken,
        long expiresIn,
        String tenant,
        String companyName,
        String username,
        boolean master,
        boolean passwordExpired) {

    /** the same answer without the tokens (panel: they were delivered as cookies) */
    public SessionResponseDTO withoutTokens() {
        return new SessionResponseDTO(null, null, expiresIn, tenant, companyName, username, master, passwordExpired);
    }
}

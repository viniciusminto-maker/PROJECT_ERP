package com.projecterp.ponto.dtos.auth;

/** the authenticator of the user: on/off, and whether it is mandatory for this user (master with MFA_MASTER=1) */
public record MfaStatusDTO(boolean enabled, boolean required) {}

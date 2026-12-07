package com.projecterp.ponto.dtos.auth;

/** the new secret (base32) and the otpauth:// URI the screen turns into a QR code */
public record MfaSecretDTO(String secret, String uri) {}

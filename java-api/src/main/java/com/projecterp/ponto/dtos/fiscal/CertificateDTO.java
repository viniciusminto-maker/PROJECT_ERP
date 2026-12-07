package com.projecterp.ponto.dtos.fiscal;

/** The signing certificate of the server (old certificado: configurado, titular, validade, vencido). */
public record CertificateDTO(boolean configured, String holder, String validUntil, Boolean expired) {}

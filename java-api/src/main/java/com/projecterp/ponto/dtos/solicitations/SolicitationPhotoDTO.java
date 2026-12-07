package com.projecterp.ponto.dtos.solicitations;

/** The photo of a medical certificate: bytes and content type (image/jpeg or image/png). */
public record SolicitationPhotoDTO(byte[] bytes, String contentType) {}

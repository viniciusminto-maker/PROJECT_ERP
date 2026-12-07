package com.projecterp.ponto.dtos.persons;

/** the face photo encoded for the answer: the bytes and their media type (image/jpeg, image/png, image/webp) */
public record PersonPhotoDTO(byte[] bytes, String mediaType) {}

package com.projecterp.ponto.dtos.registrations;

/** a file answer: name, content type and bytes */
public record FileDTO(String fileName, String contentType, byte[] content) {}

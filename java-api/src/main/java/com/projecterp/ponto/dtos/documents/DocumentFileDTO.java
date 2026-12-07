package com.projecterp.ponto.dtos.documents;

/** a file to send back: content type, file name and bytes */
public record DocumentFileDTO(String contentType, String fileName, byte[] body) {}

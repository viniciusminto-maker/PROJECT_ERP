package com.projecterp.ponto.dtos.ppe;

/** the term PDF of a completed movement for the app */
public record AppTermDTO(String code, String type, String fileName, String pdfBase64) {}

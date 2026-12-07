package com.projecterp.ponto.dtos.documents;

/**
 * A converted file: type "html" (with the cleaned HTML) or "pdf" (with the PDF in base64; an image becomes a one-page
 * PDF).
 */
public record ConvertResultDTO(String type, String html, String pdfBase64) {}

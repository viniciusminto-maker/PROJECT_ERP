package com.projecterp.ponto.dtos.calculation;

/** The time card PDF for the app (old { ok, nome, pdfBase64 }). */
public record TimeCardPdfDTO(String fileName, String pdfBase64) {}

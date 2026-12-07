package com.projecterp.ponto.dtos.documents;

/** the document was signed: face similarity (%) and the text for the employee */
public record SignResultDTO(double similarity, String message) {}

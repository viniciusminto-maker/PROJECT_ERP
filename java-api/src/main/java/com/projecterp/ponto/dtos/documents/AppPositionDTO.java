package com.projecterp.ponto.dtos.documents;

/** where the signature goes: PDF page and box (fractions), or html marker|end */
public record AppPositionDTO(Integer page, Float x, Float y, Float w, Float h, String html) {}

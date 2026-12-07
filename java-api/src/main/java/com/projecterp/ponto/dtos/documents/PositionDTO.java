package com.projecterp.ponto.dtos.documents;

import jakarta.validation.constraints.Pattern;

/**
 * Where the signature goes. PDF: page (1-based; empty/-1 = last page) and the box as fractions of the page (0..1).
 * HTML: "marker" (replaces {{ASSINATURA}}) or "end".
 */
public record PositionDTO(
        Integer page,
        Double x,
        Double y,
        Double w,
        Double h,
        @Pattern(regexp = "marker|end", message = "Posição inválida.") String html) {}

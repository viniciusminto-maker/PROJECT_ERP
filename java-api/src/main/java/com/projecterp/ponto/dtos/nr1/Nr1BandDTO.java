package com.projecterp.ponto.dtos.nr1;

/**
 * a band of the NR-1 index: from (inclusive) .. to (exclusive), label and advice shown on the screen (PT-BR), color and
 * level 0 (favorable) .. 4 (very high)
 */
public record Nr1BandDTO(double from, double to, String label, String color, int level, String advice) {}

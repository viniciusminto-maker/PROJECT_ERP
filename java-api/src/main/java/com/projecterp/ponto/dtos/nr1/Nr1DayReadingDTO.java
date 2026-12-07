package com.projecterp.ponto.dtos.nr1;

/** one reading of a day: when (ISO instant), source, serial, confidence and the analysis (null = no analysis) */
public record Nr1DayReadingDTO(
        String takenAt,
        String source,
        String serial,
        double confidence,
        Double serenity,
        Double discomfort,
        Double sadness,
        Double tension,
        Double fatigue,
        Double stress,
        Double smile,
        Nr1TraitsDTO traits) {}

package com.projecterp.ponto.dtos.clocking;

/*
 * Result of learning a face sample (old gravado, motivo, amostras, cadastro, aprendidas). reason (PT-BR) only when not
 * saved: "amostra inválida", "sem face cadastrada", "longe das amostras do cadastro", "amostra repetida", "parece com
 * outra pessoa".
 */
public record FaceSampleResultDTO(boolean saved, String reason, Integer samples, Integer enrolled, Integer learned) {}

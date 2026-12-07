package com.projecterp.ponto.dtos.maintenance;

/** a saved group of persons */
public record BatchDTO(Integer id, String name, String who, int personCount) {}

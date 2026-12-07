package com.projecterp.ponto.dtos.ppe;

/** manager = true makes the employee a materials manager; anything else removes it */
public record ManagerSaveDTO(Boolean manager) {}

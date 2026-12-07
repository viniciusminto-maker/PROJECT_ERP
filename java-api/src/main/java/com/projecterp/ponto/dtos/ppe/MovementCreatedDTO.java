package com.projecterp.ponto.dtos.ppe;

/** @param duplicate the offlineId had already been received (nothing new was created) */
public record MovementCreatedDTO(Integer id, boolean duplicate, String message) {}

package com.projecterp.ponto.dtos.solicitations;

/** Answer of a new request. Old fields: id, mensagem -> message. */
public record SolicitationCreatedDTO(long id, String message) {}

package com.projecterp.ponto.dtos.documents;

/** the published document and how many employees received it */
public record PublishResultDTO(int id, int recipientCount, String message) {}

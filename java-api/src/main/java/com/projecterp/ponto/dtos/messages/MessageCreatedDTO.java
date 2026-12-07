package com.projecterp.ponto.dtos.messages;

/** the message saved and the text the screen shows */
public record MessageCreatedDTO(EmployeeMessageDTO item, String message) {}

package com.projecterp.ponto.dtos.messages;

import com.projecterp.ponto.enums.MessageMode;

/** a message the app shows now, before the punch confirmation */
public record AppMessageDTO(Integer id, String text, MessageMode mode, Integer durationSeconds) {}

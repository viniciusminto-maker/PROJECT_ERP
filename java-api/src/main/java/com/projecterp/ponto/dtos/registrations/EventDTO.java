package com.projecterp.ponto.dtos.registrations;

import java.math.BigDecimal;

/** an active event for the event fields: id, code, description, factor */
public record EventDTO(Integer id, Integer code, String description, BigDecimal factor) {}

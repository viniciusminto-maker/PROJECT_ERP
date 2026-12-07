package com.projecterp.ponto.dtos.registrations;

import java.math.BigDecimal;

/** an overtime band: the event and the time it goes up to ("HH:MM"; empty = 99:59) */
public record OvertimeBandDTO(Integer eventId, Integer code, String description, BigDecimal factor, String until) {}

package com.projecterp.ponto.dtos.events;

/** an event nature: stored code (DN, NN, DE, DC, FA, DP), name and sign (+/-) */
public record EventNatureDTO(String code, String name, String sign) {}

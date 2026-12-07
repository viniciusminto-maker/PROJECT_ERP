package com.projecterp.ponto.dtos.persons;

/** an item of a registration list: id, code (as text: some Saturno codes are text) and the label */
public record LookupItemDTO(Integer id, String code, String label) {}

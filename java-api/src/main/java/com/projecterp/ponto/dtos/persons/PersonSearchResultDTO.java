package com.projecterp.ponto.dtos.persons;

/** a person found by badge or CPF */
public record PersonSearchResultDTO(Integer id, String name, Long badge, String cpf, boolean hasPhoto) {}

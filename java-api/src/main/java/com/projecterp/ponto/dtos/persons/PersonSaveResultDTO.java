package com.projecterp.ponto.dtos.persons;

/** the saved person and the warning to show (no CPF, CPF active elsewhere...; null when none) */
public record PersonSaveResultDTO(Integer id, String warning) {}

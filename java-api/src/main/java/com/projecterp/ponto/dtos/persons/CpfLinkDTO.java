package com.projecterp.ponto.dtos.persons;

/** another active record with the same CPF */
public record CpfLinkDTO(Integer id, String name, Long badge, String company, boolean dualLink, String linkNumber) {}

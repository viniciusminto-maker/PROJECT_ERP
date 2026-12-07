package com.projecterp.ponto.dtos.persons;

/** an active record (link) of the CPF */
public record CpfPersonLinkDTO(
        Integer id, String payrollCode, Long badge, String company, String jobTitle, String cnpj, String linkNumber) {}

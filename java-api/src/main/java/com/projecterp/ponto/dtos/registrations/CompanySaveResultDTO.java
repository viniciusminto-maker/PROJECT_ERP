package com.projecterp.ponto.dtos.registrations;

/** a company saved: id, message and the warning of another company with the same CNPJ/CPF (or null) */
public record CompanySaveResultDTO(Integer id, String message, String warning) {}

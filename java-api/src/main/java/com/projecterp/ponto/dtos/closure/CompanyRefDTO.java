package com.projecterp.ponto.dtos.closure;

import java.time.LocalDate;

/** A company and its open period (old empresa: id, codigo, nome, ini, fim). */
public record CompanyRefDTO(Integer id, Integer code, String name, LocalDate start, LocalDate end) {}

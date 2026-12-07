package com.projecterp.ponto.dtos.fiscal;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * POST /api/fiscal/afd (old serie, ini, fim, empresa, inpi). A REP-P series (RP + document) ignores the period: the
 * whole ARP of the establishment goes out.
 */
public record AfdRequestDTO(
        @Size(max = 40, message = "REP inválido.") String serial,
        LocalDate start,
        LocalDate end,
        Integer companyId,
        @Size(max = 40, message = "Registro do INPI grande demais.") String inpi) {}

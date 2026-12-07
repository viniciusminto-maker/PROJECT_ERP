package com.projecterp.ponto.dtos.nr1;

import jakarta.validation.constraints.Size;

/**
 * switching the NR-1 of a company (or of every company of a tenant) on or off: switching on needs the legal basis
 * (at least 10 characters) and the accepted term; both need the responsible person (full name and a valid CPF)
 */
public record Nr1ActivationDTO(
        Boolean active,
        @Size(max = 4000, message = "Base legal grande demais.") String legalBasis,
        @Size(max = 200, message = "Nome do responsável grande demais.") String responsibleName,
        @Size(max = 20, message = "CPF do responsável inválido.") String responsibleCpf,
        Boolean termAccepted) {

    public boolean switchingOn() {
        return Boolean.TRUE.equals(active);
    }
}

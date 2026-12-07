package com.projecterp.ponto.dtos.fiscal;

import jakarta.validation.constraints.Size;

/** body of POST /api/fiscal/config (the same fields FiscalConfigDTO answers): INPI, responsible CPF and location */
public record FiscalConfigSaveDTO(
        @Size(max = 100, message = "Registro do INPI grande demais.") String inpi,
        @Size(max = 30, message = "CPF do responsável deve ter 11 dígitos.") String responsibleCpf,
        @Size(max = 300, message = "Local grande demais.") String location) {}

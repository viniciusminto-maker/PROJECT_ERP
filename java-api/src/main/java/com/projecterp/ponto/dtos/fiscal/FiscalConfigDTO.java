package com.projecterp.ponto.dtos.fiscal;

/**
 * REP-P configuration of the tenant (old inpi, cpf, local): INPI registration of the program, CPF of the responsible
 * person and the place of work printed on the receipt. The body of POST /api/fiscal/config is FiscalConfigSaveDTO.
 */
public record FiscalConfigDTO(String inpi, String responsibleCpf, String location) {}

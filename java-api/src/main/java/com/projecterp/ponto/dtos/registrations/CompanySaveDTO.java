package com.projecterp.ponto.dtos.registrations;

import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * create/update of a company. The rules (required fields, CNPJ/CPF, CEP, CAEPF, CNO, repeated code) are checked in the
 * service with the screen messages. logoBase64: a new logo (data URL or base64, up to 5 MB); removeLogo=true removes
 * it; neither = the logo stays.
 */
public record CompanySaveDTO(
        Integer code,
        @Size(max = 1000, message = "Razão social grande demais.") String legalName,
        @Size(max = 1000, message = "Nome fantasia grande demais.") String tradeName,
        String documentType,
        @Size(max = 100, message = "Documento grande demais.") String document,
        @Size(max = 100, message = "CEI grande demais.") String cei,
        @Size(max = 100, message = "CAEPF grande demais.") String caepf,
        @Size(max = 100, message = "CNO grande demais.") String cno,
        @Size(max = 100, message = "Inscrição estadual grande demais.") String stateRegistration,
        @Size(max = 100, message = "CEP grande demais.") String zipCode,
        @Size(max = 1000, message = "Endereço grande demais.") String address,
        @Size(max = 100, message = "Número grande demais.") String number,
        @Size(max = 1000, message = "Complemento grande demais.") String complement,
        @Size(max = 1000, message = "Bairro grande demais.") String district,
        Integer cityId,
        @Size(max = 200, message = "Cidade grande demais.") String city,
        @Size(max = 10, message = "UF grande demais.") String state,
        @Size(max = 100, message = "Telefone grande demais.") String phone,
        @Size(max = 2000, message = "Mensagem grande demais.") String hourBankReceiptMessage,
        LocalDate periodStart,
        LocalDate periodEnd,
        String logoBase64,
        Boolean removeLogo) {}

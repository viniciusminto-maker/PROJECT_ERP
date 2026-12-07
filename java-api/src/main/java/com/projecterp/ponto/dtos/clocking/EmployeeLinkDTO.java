package com.projecterp.ponto.dtos.clocking;

/*
 * An active bond of the same person (double bond: same CPF in more than one registration). Old fields: pk, nome, folha,
 * cracha, empresaId, empresa, cargo, cnpj, vinculo.
 *
 * @param link number of the bond (12th digit of the CPF field), null without one
 */
public record EmployeeLinkDTO(
        Integer employeeId,
        String name,
        String payrollCode,
        Long badge,
        Integer companyId,
        String company,
        String jobTitle,
        String cnpj,
        String link) {}

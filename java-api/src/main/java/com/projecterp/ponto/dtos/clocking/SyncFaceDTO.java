package com.projecterp.ponto.dtos.clocking;

import java.util.List;

/*
 * A face for the offline app (GET/POST /api/sync/faces). Old fields: pk, nome, cracha, folha, imagem, descriptor, base,
 * grupo, cpfHash, empresa, duplo, vinculos, nr1. A device gets no photo, no CPF hash and an opaque double-bond group.
 *
 * @param descriptor the stored descriptors (JSON text, as saved)
 * @param baseSamples how many of the first samples come from the registration (old base)
 * @param group double-bond group (same CPF): HMAC of the server on a device, null without double bond
 */
public record SyncFaceDTO(
        Integer employeeId,
        String name,
        Long badge,
        String payrollCode,
        String image,
        String descriptor,
        int baseSamples,
        String group,
        String cpfHash,
        String company,
        boolean doubleBond,
        List<Link> links,
        boolean nr1) {

    /** an active bond of the person (old vinculos[]: pk, folha, cracha, empresa, cargo, cnpj, vinculo, nr1) */
    public record Link(
            Integer employeeId,
            String payrollCode,
            Long badge,
            String company,
            String jobTitle,
            String cnpj,
            String link,
            boolean nr1) {}
}

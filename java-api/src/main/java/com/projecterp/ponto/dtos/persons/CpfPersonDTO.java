package com.projecterp.ponto.dtos.persons;

import java.util.List;

/** the person of a CPF for the app: key "cpf:<hash>", name, the CPF hash and the active links */
public record CpfPersonDTO(String key, String name, String cpfHash, List<CpfPersonLinkDTO> links) {}

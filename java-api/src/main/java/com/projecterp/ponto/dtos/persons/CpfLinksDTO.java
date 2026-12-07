package com.projecterp.ponto.dtos.persons;

import java.util.List;

/** the other records of a CPF, the link number suggested for this one and the records still without a number */
public record CpfLinksDTO(
        List<CpfLinkDTO> others, Integer suggestedLinkNumber, List<UnnumberedLinkDTO> withoutNumber) {}

package com.projecterp.ponto.dtos.persons;

/** a record of the same CPF without a link number and the number suggested for it */
public record UnnumberedLinkDTO(Long badge, String company, Integer suggestedLinkNumber) {}

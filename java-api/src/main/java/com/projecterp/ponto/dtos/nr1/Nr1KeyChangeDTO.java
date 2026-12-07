package com.projecterp.ponto.dtos.nr1;

/** result of switching the key in the all-tenants screen: how many companies changed and the text for the user */
public record Nr1KeyChangeDTO(int companies, String message) {}

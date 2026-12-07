package com.projecterp.ponto.dtos.imports;

/** A SQL Server database with the Saturno tables. Old fields: nome -> name, tabelas -> tableCount, funcionarios -> employeeCount. */
public record SaturnoDatabaseDTO(String name, int tableCount, int employeeCount) {}

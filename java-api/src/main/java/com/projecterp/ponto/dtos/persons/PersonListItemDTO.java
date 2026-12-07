package com.projecterp.ponto.dtos.persons;

import java.time.LocalDate;

/** a row of the person list */
public record PersonListItemDTO(
        Integer id,
        Long badge,
        String payrollCode,
        String name,
        String cpf,
        String company,
        String department,
        String jobTitle,
        LocalDate admissionDate,
        boolean dismissed,
        Integer faceId,
        boolean hasPhoto,
        boolean hasDescriptor) {}

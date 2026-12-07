package com.projecterp.ponto.dtos.documents;

/** an active employee that can receive a document (publish screen) */
public record DocumentPersonDTO(
        int personId,
        String name,
        Long badge,
        Integer companyId,
        String company,
        String department,
        String jobTitle,
        boolean hasFace) {}

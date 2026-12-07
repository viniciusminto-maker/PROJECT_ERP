package com.projecterp.ponto.dtos.dashboard;

/**
 * An event with its dashboard class and absence group.
 *
 * @param nature nature code of the event (DE, NN, DN, DC, FA, DP... or null)
 * @param cssClass overtime, night, normal, credit, negative, leave, vacation or other
 * @param absenceType the group the absence chart shows (PT-BR text: Faltas, Atrasos...)
 */
public record DashboardEventDTO(
        Integer id,
        String description,
        String nature,
        double factor,
        boolean medicalCertificate,
        String cssClass,
        String absenceType) {}

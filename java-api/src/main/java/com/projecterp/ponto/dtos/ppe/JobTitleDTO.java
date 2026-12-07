package com.projecterp.ponto.dtos.ppe;

/**
 * a job title with how many active employees have it and the profiles linked to it
 *
 * @param profiles profile descriptions separated by ", " (null without profiles)
 */
public record JobTitleDTO(int id, Integer code, String description, int activeEmployeeCount, String profiles) {}

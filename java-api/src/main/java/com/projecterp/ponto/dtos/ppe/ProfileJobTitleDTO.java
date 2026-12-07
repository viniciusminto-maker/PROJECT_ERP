package com.projecterp.ponto.dtos.ppe;

/** a job title linked to a profile */
public record ProfileJobTitleDTO(int profileId, int jobTitleId, String description) {}

package com.projecterp.ponto.dtos.ppe;

import java.util.List;

/** a materials profile (by job title) */
public record ProfileDTO(
        int id,
        String code,
        String description,
        boolean active,
        List<ProfileMaterialDTO> materials,
        List<ProfileJobTitleDTO> jobTitles) {}

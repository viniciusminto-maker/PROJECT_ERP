package com.projecterp.ponto.dtos.ppe;

/** an active employee in the offline package */
public record OfflinePersonDTO(
        int personId, String name, Long badge, String jobTitle, Integer jobTitleId, boolean hasFace) {}

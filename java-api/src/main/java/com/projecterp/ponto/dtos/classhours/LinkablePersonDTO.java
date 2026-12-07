package com.projecterp.ponto.dtos.classhours;

/** an active employee that can be linked to a class hour (teachers first) */
public record LinkablePersonDTO(Integer personId, String name, Long badge, boolean teacher) {}

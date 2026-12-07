package com.projecterp.ponto.dtos.documents;

/** where the phone was when signing (accuracy in meters) */
public record GeoDTO(Double lat, Double lng, Double accuracy) {}

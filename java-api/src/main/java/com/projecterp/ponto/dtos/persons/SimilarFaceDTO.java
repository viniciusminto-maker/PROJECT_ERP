package com.projecterp.ponto.dtos.persons;

/** the other person whose face is too similar (similarity in %) */
public record SimilarFaceDTO(Integer personId, String name, long similarity) {}

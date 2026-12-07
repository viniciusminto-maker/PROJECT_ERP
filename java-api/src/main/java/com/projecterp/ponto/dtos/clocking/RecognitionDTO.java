package com.projecterp.ponto.dtos.clocking;

import java.util.List;

/*
 * Answer of the face recognition (old ok, matched, autoConfirm, best, second, candidates). Without a match (and outside
 * the manager search) only matched=false and an empty candidates list: nobody is revealed.
 */
public record RecognitionDTO(
        boolean matched, Boolean autoConfirm, Candidate best, Candidate second, List<Candidate> candidates) {

    public static RecognitionDTO noMatch() {
        return new RecognitionDTO(false, null, null, null, List.of());
    }

    /** a recognized person (old pk, nome, cracha, distance, vinculos); links only on best */
    public record Candidate(
            Integer employeeId, String name, Long badge, double distance, List<EmployeeLinkDTO> links) {}
}

package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dtos.clocking.FaceSampleResultDTO;
import com.projecterp.ponto.dtos.clocking.Nr1ReadingDTO;
import java.time.LocalDateTime;
import java.util.List;
import tools.jackson.databind.JsonNode;

/*
 * What the punch needs from the face and NR-1 modules, which are not migrated yet (they still live on the legacy
 * FaceService / Nr1ReadingService). Implemented in dao/legacy until those modules move to the new pattern; then
 * their own services implement it and the bridge goes away.
 */
public interface FaceLearningPort {
    /** learns a face sample of a punch (same rules: near the registration, not repeated, not like someone else) */
    FaceSampleResultDTO learnSample(int employeeId, List<Double> descriptor);

    /** saves the NR-1 reading of the face at the punch; null when NR-1 is off for the company or the reading fails */
    Nr1ReadingDTO saveNr1(String serial, int employeeId, LocalDateTime punchTime, JsonNode face, String source);
}

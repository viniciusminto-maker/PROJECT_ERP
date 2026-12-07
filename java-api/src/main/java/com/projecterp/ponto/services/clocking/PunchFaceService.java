package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dtos.clocking.FaceSampleResultDTO;
import com.projecterp.ponto.dtos.clocking.Nr1ReadingDTO;
import com.projecterp.ponto.dtos.face.FaceLearnResultDTO;
import com.projecterp.ponto.services.face.FaceService;
import com.projecterp.ponto.services.nr1.Nr1ReadingService;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/*
 * What the punch needs from the face and NR-1 modules (FaceLearningPort), now both migrated: the face sample is learned
 * by services/face/FaceService and the NR-1 reading is stored by services/nr1/Nr1ReadingService (same engine and table
 * as the NR-1 screens). Replaces the legacy bridge (dao/legacy/LegacyFaceLearningBridge).
 */
@Service
@RequiredArgsConstructor
public class PunchFaceService implements FaceLearningPort {
    private final FaceService faces;
    private final Nr1ReadingService nr1;

    @Override
    public FaceSampleResultDTO learnSample(int employeeId, List<Double> descriptor) {
        FaceLearnResultDTO r = faces.learnSample(employeeId, descriptor);
        return new FaceSampleResultDTO(r.saved(), r.reason(), r.samples(), r.registrationSamples(), r.learnedSamples());
    }

    @Override
    public Nr1ReadingDTO saveNr1(String serial, int employeeId, LocalDateTime punchTime, JsonNode face, String source) {
        return nr1.saveForPunch(serial, employeeId, punchTime, face, source);
    }
}

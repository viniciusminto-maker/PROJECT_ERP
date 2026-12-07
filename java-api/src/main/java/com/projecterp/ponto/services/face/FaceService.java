package com.projecterp.ponto.services.face;

import com.projecterp.ponto.dao.face.FaceDAO;
import com.projecterp.ponto.dtos.face.FaceLearnResultDTO;
import com.projecterp.ponto.utils.FaceUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Face recognition support of the migrated modules (persons, documents): the faces of the other persons (against a
 * registration of someone else's face) and the learning of the face registration (a sample is added only when it is
 * close to the registration samples, not a repetition and not similar to anybody else; at most 20 learned samples are
 * kept after the registration ones). The math is in utils/FaceUtils; the database in dao/face/FaceDAO.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FaceService {
    private final FaceDAO faces;

    /** faces of the OTHER persons (not the person nor, in a double link, the records of the same CPF), normalized */
    @Transactional(readOnly = true)
    public List<FaceUtils.Candidate> othersFaces(int personId) {
        String cpfKey = faces.cpfKey(personId);
        List<FaceUtils.Candidate> out = new ArrayList<>();
        for (FaceDAO.OtherFaceRow r : faces.othersFaces(personId, cpfKey))
            out.add(new FaceUtils.Candidate(
                    toInt(r.personKey()), r.name(), FaceUtils.normalizedDescriptors(r.descriptorJson())));
        return out;
    }

    /** learns a sample (128 numbers) for the person's face registration */
    @Transactional
    public FaceLearnResultDTO learnSample(int personId, List<? extends Number> sample) {
        double[] raw = FaceUtils.fromList(sample);
        if (raw == null) return FaceLearnResultDTO.refused("amostra inválida");
        FaceDAO.FaceRow face = faces.enrolledFace(personId, faces.cpfKey(personId));
        List<double[]> current = face == null
                ? List.of()
                : Objects.requireNonNullElse(FaceUtils.parseDescriptors(face.descriptorJson()), List.of());
        if (current.isEmpty()) return FaceLearnResultDTO.refused("sem face cadastrada");
        double[] n = FaceUtils.normalize(raw);
        int registration = registrationCount(face.registrationSamples(), current.size());
        String refusal = refusal(n, current, registration, toInt(face.personKey()));
        if (refusal != null) return FaceLearnResultDTO.refused(refusal);
        List<double[]> kept = keep(current, registration, rounded(raw));
        faces.updateDescriptor(face.personKey(), FaceUtils.toJson(kept));
        return new FaceLearnResultDTO(true, null, kept.size(), registration, kept.size() - registration);
    }

    /** how many samples at the start are the registration's (at least 1, at most all) */
    static int registrationCount(Integer stored, int total) {
        int base = stored == null || stored == 0 ? 1 : stored;
        return Math.max(1, Math.min(total, base));
    }

    private String refusal(double[] n, List<double[]> current, int registration, Integer owner) {
        double registeredMin = Double.POSITIVE_INFINITY;
        for (double[] x : current.subList(0, registration))
            registeredMin = Math.min(registeredMin, FaceUtils.euclid(FaceUtils.normalize(x), n));
        if (registeredMin > FaceUtils.LEARN_ORIGIN) return "longe das amostras do cadastro";
        double minAll = Double.POSITIVE_INFINITY;
        for (double[] x : current) minAll = Math.min(minAll, FaceUtils.euclid(FaceUtils.normalize(x), n));
        if (minAll < FaceUtils.REPEATED_SAMPLE) return "amostra repetida";
        FaceUtils.Match other = FaceUtils.mostSimilar(n, othersFaces(owner == null ? 0 : owner));
        if (other.distance() < FaceUtils.OTHER_MIN) return "parece com outra pessoa";
        return null;
    }

    /** registration samples + the last 20 of (learned samples + the new one) */
    static List<double[]> keep(List<double[]> current, int registration, double[] sample) {
        List<double[]> learned = new ArrayList<>(current.subList(registration, current.size()));
        learned.add(sample);
        List<double[]> out = new ArrayList<>(current.subList(0, registration));
        out.addAll(learned.subList(Math.max(0, learned.size() - FaceUtils.MAX_LEARNED), learned.size()));
        return out;
    }

    private static double[] rounded(double[] raw) {
        double[] o = new double[raw.length];
        for (int i = 0; i < raw.length; i++) o[i] = FaceUtils.round6(raw[i]);
        return o;
    }

    private static Integer toInt(String key) {
        try {
            return key == null ? null : Integer.valueOf(key.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

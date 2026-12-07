package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dao.clocking.ClockingDAO;
import com.projecterp.ponto.dao.clocking.ClockingDAO.FaceRow;
import com.projecterp.ponto.dao.clocking.ClockingDAO.LinkRow;
import com.projecterp.ponto.dao.clocking.ClockingDAO.SyncFaceRow;
import com.projecterp.ponto.dtos.clocking.EmployeeLinkDTO;
import com.projecterp.ponto.dtos.clocking.FaceSampleDTO;
import com.projecterp.ponto.dtos.clocking.FaceSampleResultDTO;
import com.projecterp.ponto.dtos.clocking.RecognitionDTO;
import com.projecterp.ponto.dtos.clocking.RecognitionDTO.Candidate;
import com.projecterp.ponto.dtos.clocking.RecognizeDTO;
import com.projecterp.ponto.dtos.clocking.SyncFaceDTO;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.Mfa;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.FaceUtils;
import com.projecterp.ponto.utils.HashUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Face recognition of the web clock and the faces of the offline app:
 *   - recognize: the closest person by face descriptor; double bond (same CPF) counts as one person; refuses when the
 *     second is too close (false positive). A punch only learns WHO was recognized; the list of the most similar is
 *     only for the manager search of the PPE screen ("search": true, never on a device);
 *   - sync faces: a device gets only the descriptors of its companies, without photo, without the CPF hash and with an
 *     opaque double-bond group (HMAC of the server);
 *   - sample: learning of the registration from a punch with 75%+ (face module, through FaceLearningPort).
 * Same numbers as the app (FaceUtils.LIMIT, MARGIN, AUTO).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FaceRecognitionService {
    /** the second is too close when it is within this absolute distance AND this ratio of the best */
    static final double CLOSE_ABSOLUTE = 0.08;

    static final double CLOSE_RATIO = 1.30;

    /** smallest distance used in the ratio */
    static final double MIN_DISTANCE = 0.01;

    /** the manager search lists this many people */
    static final int SEARCH_CANDIDATES = 5;

    private final ClockingDAO clocking;
    private final CompanyScopeService scope;
    private final FaceLearningPort learning;

    /** the best distance of a person (or of a double-bond group) */
    private record Match(FaceRow row, double distance) {}

    /* ------------------------------------------------------------------ recognize */

    @Transactional(readOnly = true)
    public RecognitionDTO recognize(RecognizeDTO body, CredentialsDTO who) {
        List<double[]> targets = targets(body);
        if (targets.isEmpty()) throw new InvalidRequestException("Leitura do rosto inválida.");
        List<Match> ranked = rank(targets, clocking.faces(who.companyIds()));
        if (ranked.isEmpty()) return RecognitionDTO.noMatch();
        Match best = ranked.get(0), second = ranked.size() > 1 ? ranked.get(1) : null;
        boolean distinct = second == null || !tooClose(best.distance(), second.distance());
        boolean matched = best.distance() <= FaceUtils.LIMIT && distinct;
        boolean search = Boolean.TRUE.equals(body.search()) && !who.device();
        if (!matched && !search) return RecognitionDTO.noMatch();
        List<EmployeeLinkDTO> links = linksOf(parseId(best.row().employeeId()), who.companyIds());
        List<Candidate> candidates = search
                ? ranked.subList(0, Math.min(SEARCH_CANDIDATES, ranked.size())).stream()
                        .map(m -> candidate(m, null))
                        .toList()
                : List.of();
        return new RecognitionDTO(
                matched,
                best.distance() <= FaceUtils.AUTO && distinct && links.size() <= 1,
                bestCandidate(best, links),
                search && second != null ? candidate(second, null) : null,
                candidates);
    }

    /** the descriptors sent (128 numbers each), normalized */
    private static List<double[]> targets(RecognizeDTO body) {
        List<List<Double>> raw = new ArrayList<>();
        if (body.descriptors() != null && !body.descriptors().isEmpty()) raw.addAll(body.descriptors());
        else if (body.descriptor() != null) raw.add(body.descriptor());
        List<double[]> out = new ArrayList<>();
        for (List<Double> d : raw) {
            if (d == null || d.size() != Constants.FACE_DESCRIPTOR_SIZE || d.contains(null)) continue;
            double[] n = FaceUtils.normalize(
                    d.stream().mapToDouble(Double::doubleValue).toArray());
            if (n != null) out.add(n);
        }
        return out;
    }

    /** the best distance of each person (a double bond with a valid CPF is one group), closest first */
    private static List<Match> rank(List<double[]> targets, List<FaceRow> faces) {
        Map<String, Match> groups = new LinkedHashMap<>();
        for (FaceRow row : faces) {
            List<double[]> samples = normalized(FaceUtils.parseDescriptors(row.descriptor()));
            if (samples == null) continue;
            double best = Double.POSITIVE_INFINITY;
            for (double[] a : targets) best = Math.min(best, FaceUtils.personScore(a, samples));
            if (best == Double.POSITIVE_INFINITY) continue;
            String key =
                    row.doubleBond() && validCpf(row.cpf()) ? "cpf:" + cpfBase(row.cpf()) : "pk:" + row.employeeId();
            Match g = groups.get(key);
            if (g == null || best < g.distance()) groups.put(key, new Match(row, best));
        }
        List<Match> ranked = new ArrayList<>(groups.values());
        ranked.sort(Comparator.comparingDouble(Match::distance));
        return ranked;
    }

    private static List<double[]> normalized(List<double[]> samples) {
        if (samples == null) return null;
        List<double[]> out = new ArrayList<>();
        for (double[] d : samples) {
            double[] n = FaceUtils.normalize(d);
            if (n != null) out.add(n);
        }
        return out;
    }

    static boolean tooClose(double best, double second) {
        double absolute = second - best, ratio = second / Math.max(best, MIN_DISTANCE);
        return absolute < CLOSE_ABSOLUTE && ratio < CLOSE_RATIO || absolute < FaceUtils.MARGIN;
    }

    /** the best with his active bonds; when he is not among them, the first bond answers (same person) */
    private static Candidate bestCandidate(Match best, List<EmployeeLinkDTO> links) {
        Candidate c = candidate(best, links);
        if (!links.isEmpty() && links.stream().noneMatch(l -> l.employeeId().equals(c.employeeId())))
            return new Candidate(
                    links.get(0).employeeId(), c.name(), links.get(0).badge(), c.distance(), links);
        return c;
    }

    private static Candidate candidate(Match m, List<EmployeeLinkDTO> links) {
        String name = m.row().name() != null && !m.row().name().isEmpty()
                ? m.row().name()
                : "ID " + m.row().employeeId();
        return new Candidate(
                parseId(m.row().employeeId()),
                name,
                m.row().badge(),
                BigDecimal.valueOf(m.distance())
                        .setScale(4, RoundingMode.HALF_UP)
                        .doubleValue(),
                links);
    }

    /** the active bonds of the same person (double bond) within the caller's companies */
    private List<EmployeeLinkDTO> linksOf(Integer employeeId, List<Integer> companies) {
        if (employeeId == null) return List.of();
        ClockingDAO.PunchPersonRow target = clocking.cpfOf(employeeId);
        String key = target != null && target.doubleBond() && validCpf(target.cpf()) ? cpfBase(target.cpf()) : null;
        return clocking.activeLinksOf(employeeId, key, companies).stream()
                .sorted(Comparator.comparing(
                                (LinkRow l) -> link(l.cpf()), Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(LinkRow::employeeId))
                .map(l -> new EmployeeLinkDTO(
                        l.employeeId(),
                        l.name(),
                        l.payrollCode(),
                        l.badge(),
                        l.companyId(),
                        l.company(),
                        l.jobTitle(),
                        l.cnpj(),
                        link(l.cpf())))
                .toList();
    }

    private static String link(String cpf) {
        String v = linkCpf(cpf);
        return v.isEmpty() ? null : v;
    }

    private static Integer parseId(String id) {
        try {
            return id == null ? null : Integer.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /* ------------------------------------------------------------------ faces of the offline app */

    /** "since" of GET /api/sync/faces: a date ("yyyy-mm-dd") or a date-time (with or without offset); empty = all */
    public static LocalDateTime since(String text) {
        if (text == null || text.isBlank()) return null;
        String t = text.trim();
        if (t.length() == 10) {
            try {
                return java.time.LocalDate.parse(t).atStartOfDay();
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidRequestException("since inválido");
            }
        }
        LocalDateTime d = com.projecterp.ponto.model.PunchTimeRules.parse(t, Constants.ZONE);
        if (d == null) throw new InvalidRequestException("since inválido");
        return d;
    }

    @Transactional(readOnly = true)
    public List<SyncFaceDTO> facesToSync(String sinceText, CredentialsDTO who) {
        return facesToSync(since(sinceText), who);
    }

    @Transactional(readOnly = true)
    public List<SyncFaceDTO> facesToSync(LocalDateTime since, CredentialsDTO who) {
        List<SyncFaceRow> faces = clocking.syncFaces(since, who.companyIds());
        List<LinkRow> links = clocking.activeLinks();
        Map<String, List<LinkRow>> byCpf = new LinkedHashMap<>();
        Map<Integer, LinkRow> byId = new HashMap<>();
        for (LinkRow x : links) {
            byId.put(x.employeeId(), x);
            if (x.doubleBond() && validCpf(x.cpf()))
                byCpf.computeIfAbsent(cpfBase(x.cpf()), k -> new ArrayList<>()).add(x);
        }
        for (List<LinkRow> l : byCpf.values()) l.sort(Comparator.comparing(x -> linkOrZero(x.cpf())));
        List<SyncFaceDTO> out = new ArrayList<>();
        for (SyncFaceRow x : faces) {
            SyncFaceDTO face = syncFace(x, byCpf, byId, who);
            if (face != null) out.add(face);
        }
        if (who.device())
            log.info("[sync/faces] device {} ({}) got {} face(s)", who.deviceId(), who.tenant(), out.size());
        return out;
    }

    private static SyncFaceDTO syncFace(
            SyncFaceRow x, Map<String, List<LinkRow>> byCpf, Map<Integer, LinkRow> byId, CredentialsDTO who) {
        boolean device = who.device();
        String key = x.doubleBond() && validCpf(x.cpf()) ? cpfBase(x.cpf()) : null;
        List<LinkRow> group = key != null && byCpf.containsKey(key)
                ? byCpf.get(key)
                : byId.containsKey(x.employeeId()) ? List.of(byId.get(x.employeeId())) : List.of();
        if (group.isEmpty()) return null;
        LinkRow own = group.stream()
                .filter(y -> y.employeeId().equals(x.employeeId()))
                .findFirst()
                .orElse(group.get(0));
        List<SyncFaceDTO.Link> links = group.stream()
                .map(y -> new SyncFaceDTO.Link(
                        y.employeeId(),
                        y.payrollCode(),
                        y.badge(),
                        y.company(),
                        y.jobTitle(),
                        y.cnpj(),
                        link(y.cpf()),
                        y.nr1()))
                .toList();
        String groupId =
                key == null ? null : device ? Mfa.opaque("grupo:" + who.tenant() + ":" + key) : hashCpf("grupo:" + key);
        String cpfHash = device || !validCpf(x.cpf()) ? null : hashCpf(cpfBase(x.cpf()));
        return new SyncFaceDTO(
                own.employeeId(),
                x.name(),
                own.badge(),
                own.payrollCode(),
                device ? null : x.image(),
                x.descriptor(),
                x.baseSamples() == null || x.baseSamples() == 0 ? 1 : x.baseSamples(),
                groupId,
                cpfHash,
                own.company(),
                group.size() > 1,
                links,
                own.nr1());
    }

    private static String linkOrZero(String cpf) {
        String v = linkCpf(cpf);
        return v.isEmpty() ? "0" : v;
    }

    /* ------------------------------------------------------------------ learning */

    public FaceSampleResultDTO learnSample(FaceSampleDTO body, CredentialsDTO who) {
        scope.checkPerson(who, body.employeeId());
        return learning.learnSample(body.employeeId(), body.descriptor());
    }

    /* ------------------------------------------------------------------ CPF of the face groups (as the app expects) */

    /** the CPF part (last 11 digits; in a double bond the 12th digit, on the left, is the link number) */
    private static String cpfBase(String cpf) {
        return CpfUtils.last11(cpf);
    }

    /** the link number of a double-bond CPF ("" when none) */
    private static String linkCpf(String cpf) {
        String d = CpfUtils.digits(cpf);
        return d.length() == 12 ? d.substring(0, 1) : "";
    }

    /** scrambled code of the CPF (the app checks the typed CPF without keeping it open) */
    private static String hashCpf(String value) {
        return HashUtils.sha256Hex("projecterp-cpf:" + value);
    }

    private static boolean validCpf(String cpf) {
        return CpfUtils.isUsableKey(cpfBase(cpf));
    }
}

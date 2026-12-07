package com.projecterp.ponto.services.persons;

import com.projecterp.ponto.dao.persons.PersonsDAO;
import com.projecterp.ponto.dtos.common.FaceRemovedDTO;
import com.projecterp.ponto.dtos.persons.FaceSaveResultDTO;
import com.projecterp.ponto.dtos.persons.PersonPhotoDTO;
import com.projecterp.ponto.dtos.persons.SimilarFaceDTO;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.face.FaceService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.FaceUtils;
import com.projecterp.ponto.utils.image.PhotoUtils;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The face photo of a person: the image (JPEG/PNG/WebP, scaled down), saving the photo with its descriptors (refused
 * when the face looks like someone else's, unless confirmed: twins) and removing it.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PersonFacesService {
    /** the image width asked is kept between these */
    static final int MIN_WIDTH = 32;

    static final int MAX_WIDTH = 2048;

    /** at most this many descriptors are stored */
    static final int MAX_DESCRIPTORS = 16;

    private static final Pattern DATA_URL =
            Pattern.compile("^data:([^;]+);base64,(.*)$", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    private final PersonsDAO persons;
    private final FaceService faces;
    private final CompanyScopeService scope;

    /** the photo in the format asked (jpeg by default, png, webp), at most width pixels wide */
    @Transactional(readOnly = true)
    public PersonPhotoDTO image(int id, String format, Integer width, CredentialsDTO who) {
        scope.checkPerson(who, id);
        String stored = persons.facePhoto(id);
        if (stored == null || stored.isEmpty()) throw new NotFoundException("Sem foto.");
        byte[] bytes = EncryptUtils.decodeLenient(cleanBase64(stored));
        if (bytes.length == 0) throw new NotFoundException("Sem foto.");
        int w = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, width == null ? 0 : width));
        BufferedImage img = PhotoUtils.downscale(PhotoUtils.read(bytes), w);
        String f = format == null ? "jpeg" : format.toLowerCase(Locale.ROOT);
        return switch (f) {
            case "png" -> new PersonPhotoDTO(encode(() -> PhotoUtils.png(img)), "image/png");
            case "webp" -> new PersonPhotoDTO(encode(() -> PhotoUtils.webp(img)), "image/webp");
            default -> new PersonPhotoDTO(encode(() -> PhotoUtils.jpeg(img)), "image/jpeg");
        };
    }

    @FunctionalInterface
    private interface Encoder {
        byte[] encode() throws IOException;
    }

    private static byte[] encode(Encoder e) {
        try {
            return e.encode();
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /** saves the photo of a person checked by the panel (company scope) */
    @Transactional
    public FaceSaveResultDTO save(
            int id,
            String imageBase64,
            List<List<Double>> descriptors,
            List<Double> descriptor,
            boolean force,
            CredentialsDTO who) {
        scope.checkPerson(who, id);
        return saveChecked(id, imageBase64, descriptors, descriptor, force);
    }

    /** saves the photo (the caller already checked who may do it) */
    @Transactional
    public FaceSaveResultDTO saveChecked(
            int id, String imageBase64, List<List<Double>> descriptors, List<Double> descriptor, boolean force) {
        if (imageBase64 == null || imageBase64.isEmpty()) throw new InvalidRequestException("Envie a foto do rosto.");
        List<double[]> list = descriptorsOf(descriptors, descriptor);
        if (!list.isEmpty() && !force) refuseLookAlike(id, list);
        if (list.size() > MAX_DESCRIPTORS) list = list.subList(0, MAX_DESCRIPTORS);
        String json = list.isEmpty() ? null : FaceUtils.toJson(rounded(list));
        persons.saveFace(id, cleanBase64(imageBase64), json, list.isEmpty() ? null : list.size());
        return new FaceSaveResultDTO(!list.isEmpty());
    }

    /** the descriptors of 128 numbers sent (the list, or the single one when the list has none) */
    static List<double[]> descriptorsOf(List<List<Double>> descriptors, List<Double> descriptor) {
        List<double[]> out = new ArrayList<>();
        if (descriptors != null)
            for (List<Double> d : descriptors)
                if (d != null && d.size() == Constants.FACE_DESCRIPTOR_SIZE) out.add(toArray(d));
        if (out.isEmpty() && descriptor != null && descriptor.size() == Constants.FACE_DESCRIPTOR_SIZE)
            out.add(toArray(descriptor));
        return out;
    }

    private static double[] toArray(List<Double> l) {
        double[] o = new double[l.size()];
        for (int i = 0; i < o.length; i++) o[i] = l.get(i) == null ? Double.NaN : l.get(i);
        return o;
    }

    private void refuseLookAlike(int id, List<double[]> list) {
        List<FaceUtils.Candidate> others = faces.othersFaces(id);
        FaceUtils.Match worst = new FaceUtils.Match(Double.POSITIVE_INFINITY, null, null);
        for (double[] d : list) {
            FaceUtils.Match m = FaceUtils.mostSimilar(FaceUtils.normalize(d), others);
            if (m.distance() < worst.distance()) worst = m;
        }
        if (worst.distance() >= FaceUtils.DUPLICATE) return;
        long similarity = Math.round((1 - worst.distance()) * 100);
        throw new ConflictException(
                "Este rosto é muito parecido com o de " + worst.name() + " (" + similarity
                        + "%): parece a mesma pessoa. Confira se a foto é do colaborador certo. Se forem gêmeos,"
                        + " confirme para salvar mesmo assim.",
                "FACE_DUPLICATED",
                new SimilarFaceDTO(worst.personId(), worst.name(), similarity));
    }

    private static List<double[]> rounded(List<double[]> list) {
        List<double[]> out = new ArrayList<>();
        for (double[] d : list) {
            double[] o = new double[d.length];
            for (int i = 0; i < d.length; i++) o[i] = FaceUtils.round6(d[i]);
            out.add(o);
        }
        return out;
    }

    @Transactional
    public FaceRemovedDTO remove(int id, CredentialsDTO who) {
        scope.checkPerson(who, id);
        int n = persons.removeFace(id);
        log.info("Face of person {} removed by {}", id, who.login());
        return new FaceRemovedDTO(n);
    }

    /** the base64 without "data:...;base64," and without spaces */
    static String cleanBase64(String value) {
        String b64 = value.trim();
        Matcher m = DATA_URL.matcher(b64);
        if (m.find()) b64 = m.group(2);
        return b64.replaceAll("\\s+", "");
    }
}

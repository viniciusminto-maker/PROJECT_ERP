package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dao.documents.DocumentsDAO.SignatureRow;
import com.projecterp.ponto.dtos.documents.AppDocumentDTO;
import com.projecterp.ponto.dtos.documents.AppDocumentItemDTO;
import com.projecterp.ponto.dtos.documents.AppDocumentsDTO;
import com.projecterp.ponto.dtos.documents.AppPositionDTO;
import com.projecterp.ponto.dtos.documents.DocumentFileDTO;
import com.projecterp.ponto.dtos.documents.GeoDTO;
import com.projecterp.ponto.dtos.documents.SignRequestDTO;
import com.projecterp.ponto.dtos.documents.SignResultDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.enums.DocumentValues.HtmlPosition;
import com.projecterp.ponto.enums.DocumentValues.Status;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.face.FaceService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.FaceUtils;
import com.projecterp.ponto.utils.HashUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/*
 * Documents in the app (device token + the employee credential): the employee's list, opening one (marks it seen) and
 * signing it with the drawn signature and a photo checked against the face registration (same rule as the punch: the
 * photo has to match the registration and must not look like anybody else). A very safe reading (75%+) also teaches the
 * face registration, after the signature is saved.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AppDocumentsService {
    /** a similarity from this value on teaches the face registration */
    static final double LEARN_FROM_SIMILARITY = 75;

    static final int MIN_SIGNATURE_BYTES = 300;
    static final int MIN_PHOTO_BYTES = 2000;
    static final int MAX_SIGNATURE_BYTES = 2_000_000;
    static final int MAX_PHOTO_BYTES = 4_000_000;

    private static final int DEVICE_MAX = 120;
    private static final int IP_MAX = 60;
    private static final int GEO_DECIMALS = 5;
    private static final Pattern DATA_URL = Pattern.compile("^data:([\\w/+.-]+);base64,([^\\n\\r\\u2028\\u2029]+)\\z");

    private static final String SIGN_HERE =
            "<div style=\"border:2px dashed #4f46e5;border-radius:8px;padding:14px;color:#4f46e5;text-align:center;margin:16px 0\">✍ Sua assinatura vai aqui</div>";
    private static final String SIGN_AT_END =
            "<div class=\"ass-bloco\" style=\"color:#4f46e5\">✍ Sua assinatura vai aqui, no fim do documento</div>";

    private final DocumentsDAO documents;
    private final DocumentRenderService render;
    private final FaceService faces;
    private final CompanyScopeService scope;

    @Transactional(readOnly = true)
    public AppDocumentsDTO list(int personId, CredentialsDTO who) {
        scope.checkEmployee(who, personId);
        List<AppDocumentItemDTO> items = documents.personDocuments(personId);
        int pending = (int) items.stream()
                .filter(x -> !Status.SIGNED.api().equals(x.status()))
                .count();
        return new AppDocumentsDTO(items, pending);
    }

    /** the employee's copy (404 none, 403 another employee's) */
    private SignatureRow ownCopy(int signatureId, int personId, CredentialsDTO who) {
        scope.checkEmployee(who, personId);
        SignatureRow a = documents.signature(signatureId);
        if (a == null) throw new NotFoundException(DocumentsService.NOT_FOUND);
        if (a.personId() != personId)
            throw new ForbiddenException("Este documento não é deste colaborador.", "FORBIDDEN");
        return a;
    }

    /** opens a copy: signed = the signed file; pending = the original with the place of the signature */
    @Transactional
    public AppDocumentDTO document(int signatureId, int personId, CredentialsDTO who) {
        SignatureRow a = ownCopy(signatureId, personId, who);
        if (a.seenAt() == null) documents.markSeen(a.id());
        String status = Status.apiOf(a.status());
        boolean pdf = DocumentValues.TYPE_PDF.equals(a.type());
        if (a.signed()) {
            DocumentFileDTO f = render.signedFile(a);
            return new AppDocumentDTO(
                    a.id(),
                    a.title(),
                    status,
                    a.signedAt(),
                    a.type(),
                    pdf ? EncryptUtils.encodeBase64(f.body()) : null,
                    DocumentValues.TYPE_HTML.equals(a.type()) ? new String(f.body(), StandardCharsets.UTF_8) : null,
                    null);
        }
        return new AppDocumentDTO(
                a.id(), a.title(), status, null, a.type(), pdf ? pdfBase64(a) : null, pendingHtml(a), position(a));
    }

    private static String pdfBase64(SignatureRow a) {
        if (a.file() == null) throw new IllegalStateException("PDF document without its file: copy " + a.id());
        return EncryptUtils.encodeBase64(a.file());
    }

    private String pendingHtml(SignatureRow a) {
        if (!DocumentValues.TYPE_HTML.equals(a.type())) return null;
        String body = DocumentRenderService.copyHtml(a).replace(DocumentRenderService.MARKER, SIGN_HERE);
        return render.htmlPage(body, HtmlPosition.MARKER.stored().equals(a.htmlPosition()) ? "" : SIGN_AT_END);
    }

    private static AppPositionDTO position(SignatureRow a) {
        return DocumentValues.TYPE_PDF.equals(a.type())
                ? new AppPositionDTO(a.page(), a.x(), a.y(), a.w(), a.h(), null)
                : new AppPositionDTO(null, null, null, null, null, HtmlPosition.apiOf(a.htmlPosition()));
    }

    /* ---------------------------------------------------------------- sign */
    @Transactional
    public SignResultDTO sign(int signatureId, SignRequestDTO in, CredentialsDTO who) {
        SignatureRow a = ownCopy(signatureId, in.personId(), who);
        if (a.signed()) throw new BusinessException("Este documento já foi assinado.");
        byte[] png = dataUrl(in.signature(), "image/png");
        byte[] jpg = dataUrl(in.photo(), "image/jpeg");
        checkImages(png, jpg);
        double[] raw = FaceUtils.fromList(in.descriptor());
        double[] target = FaceUtils.normalize(raw);
        if (target == null)
            throw new BusinessException("Não foi possível ler o rosto na foto. Tire outra, com boa luz.");
        double similarity = checkFace(in.personId(), target);
        int changed = documents.sign(new DocumentsDAO.SignatureWrite(
                a.id(),
                png,
                jpg,
                (float) similarity,
                device(in.device(), who),
                ip(who),
                geo(in.geo()),
                HashUtils.sha256Hex(contents(a))));
        if (changed == 0) throw new BusinessException("Este documento já foi assinado.");
        if (similarity >= LEARN_FROM_SIMILARITY) learnAfterCommit(in.personId(), in.descriptor(), who);
        String pct = percent(similarity);
        return new SignResultDTO(similarity, "Documento assinado (" + pct + "% de semelhança com o seu cadastro).");
    }

    /** the bytes of a data URL of the given type; null when it is not one */
    static byte[] dataUrl(String value, String type) {
        Matcher m = DATA_URL.matcher(value == null ? "" : value);
        if (!m.find() || !type.equals(m.group(1))) return null;
        return EncryptUtils.decodeLenient(m.group(2));
    }

    private static void checkImages(byte[] png, byte[] jpg) {
        if (png == null || png.length < MIN_SIGNATURE_BYTES)
            throw new BusinessException("Faça a assinatura no quadro.");
        if (jpg == null || jpg.length < MIN_PHOTO_BYTES)
            throw new BusinessException("A foto no momento da assinatura é obrigatória.");
        if (png.length > MAX_SIGNATURE_BYTES || jpg.length > MAX_PHOTO_BYTES)
            throw new BusinessException("Imagem grande demais.");
    }

    /** the photo against the registration (and against the other persons); the similarity in % with one decimal */
    private double checkFace(int personId, double[] target) {
        List<double[]> registered = new ArrayList<>();
        for (String json : documents.faceDescriptors(personId))
            registered.addAll(FaceUtils.normalizedDescriptors(json));
        if (registered.isEmpty())
            throw new BusinessException(
                    "Este colaborador não tem rosto cadastrado: peça ao RH para cadastrar antes de assinar.");
        double dist = Double.POSITIVE_INFINITY;
        for (double[] d : registered) dist = Math.min(dist, FaceUtils.euclid(target, d));
        double similarity = Math.max(0, Math.round((1 - dist) * 1000) / 10.0);
        if (dist > FaceUtils.LIMIT)
            throw new BusinessException("O rosto da foto não confere com o cadastro (" + percent(similarity)
                    + "%). Tire outra foto, olhando para a câmera.");
        FaceUtils.Match other = FaceUtils.mostSimilar(target, faces.othersFaces(personId));
        if (other.distance() - dist < FaceUtils.MARGIN)
            throw new BusinessException(
                    "A foto ficou parecida demais com outra pessoa cadastrada. Tire outra foto, de frente e com boa luz.");
        return similarity;
    }

    /** 87.5 -> "87.5", 90.0 -> "90" */
    static String percent(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    private static byte[] contents(SignatureRow a) {
        if (DocumentValues.TYPE_PDF.equals(a.type())) {
            if (a.file() == null) throw new IllegalStateException("PDF document without its file: copy " + a.id());
            return a.file();
        }
        return DocumentRenderService.copyHtml(a).getBytes(StandardCharsets.UTF_8);
    }

    private static String device(String sent, CredentialsDTO who) {
        String d = sent == null || sent.isEmpty() ? who.login() : sent;
        if (d == null) return "";
        return d.length() > DEVICE_MAX ? d.substring(0, DEVICE_MAX) : d;
    }

    private static String ip(CredentialsDTO who) {
        String ip = who.clientIp() == null
                ? ""
                : DocumentRenderService.trim(who.clientIp().split(",", -1)[0]);
        return ip.length() > IP_MAX ? ip.substring(0, IP_MAX) : ip;
    }

    /** "lat, lng (±N m)" with 5 decimals; null without a valid position */
    static String geo(GeoDTO g) {
        if (g == null || g.lat() == null || g.lng() == null || !Double.isFinite(g.lat()) || !Double.isFinite(g.lng()))
            return null;
        boolean accuracy =
                g.accuracy() != null && g.accuracy() != 0 && !g.accuracy().isNaN();
        return fixed(g.lat()) + ", " + fixed(g.lng()) + (accuracy ? " (±" + Math.round(g.accuracy()) + " m)" : "");
    }

    private static String fixed(double v) {
        return new BigDecimal(v)
                .setScale(GEO_DECIMALS, RoundingMode.HALF_UP)
                .toPlainString(); // exact binary value, like toFixed
    }

    /** after the signature is committed, the photo's descriptor teaches the face registration (in background) */
    private void learnAfterCommit(int personId, List<Double> descriptor, CredentialsDTO who) {
        Runnable learn = () -> Thread.startVirtualThread(() -> {
            try {
                Credentials.runAs(who, () -> faces.learnSample(personId, descriptor));
            } catch (RuntimeException e) {
                log.warn(ExUtils.formatEx(e)); // learning is a bonus: the signature is already saved
            }
        });
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            learn.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                learn.run();
            }
        });
    }
}

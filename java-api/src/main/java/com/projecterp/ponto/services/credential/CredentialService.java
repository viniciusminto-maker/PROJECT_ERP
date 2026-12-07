package com.projecterp.ponto.services.credential;

import com.projecterp.ponto.dao.credential.FacesDAO;
import com.projecterp.ponto.dtos.credential.CredentialDTO;
import com.projecterp.ponto.dtos.credential.CredentialRequestDTO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.model.FaceSimilarity;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Employee credential (review N2, 04/11/2026). The device token (QR) keeps working until it is deactivated; on top of
 * it, what belongs to ONE employee (requests, receipt, timesheet, documents, messages, PPE) needs a short credential,
 * issued automatically when that person's face is recognized: the server checks the face read now against the faces of
 * the registration and returns a 10-minute credential bound to the device and to that person's links (pk).
 * Format: base64url("v1|tenant|device|expires|pk,pk") + "." + base64url(HMAC-SHA256).
 */
@Service
public class CredentialService {

    /** the credential is refused (403); the message is what the app shows */
    public static final class Rejected extends ForbiddenException {
        public Rejected(String m) {
            super(m, "CREDENTIAL_REJECTED");
        }
    }

    public record Issued(String credential, long expires, List<Long> pks) {}

    /** face read now x registration: the same limit of the app's "similar face + CPF" (64%) */
    public static final double LIMIT = 0.36;

    public static final long VALIDITY_MS = 10 * 60 * 1000;

    private static final int MAX_CREDENTIAL_LENGTH = 600;

    /** key of the credentials: new at every start of the API (a credential lasts minutes; the app asks another) */
    private static final byte[] SECRET = new byte[32];

    static {
        new SecureRandom().nextBytes(SECRET);
    }

    private final FacesDAO faces;
    private final CompanyScopeService scope;

    public CredentialService(FacesDAO faces, CompanyScopeService scope) {
        this.faces = faces;
        this.scope = scope;
    }

    /** POST /api/app/credential: the device asks the credential of the employee whose face it just recognized */
    @Transactional(readOnly = true)
    public CredentialDTO issueFor(CredentialsDTO device, CredentialRequestDTO body) {
        long pk = body.employeeId() == null ? 0 : body.employeeId();
        List<Long> links = body.linkedEmployeeIds() == null ? List.of() : body.linkedEmployeeIds();
        checkCompanyScope(device, pk, links);
        double[] face = descriptor(body.faceDescriptor());
        Issued issued = issue(device.tenant(), device.deviceId(), pk, links, face, System.currentTimeMillis());
        return new CredentialDTO(issued.credential(), issued.expires(), issued.pks());
    }

    /** review A5: a device with companies only reaches their employees (CompanyScopeService) */
    private void checkCompanyScope(CredentialsDTO device, long pk, List<Long> links) {
        Set<Integer> asked = new LinkedHashSet<>();
        if (pk > 0) asked.add((int) pk);
        for (Long l : links) if (l != null && l > 0) asked.add(l.intValue());
        scope.checkPersons(device, asked);
    }

    private static double[] descriptor(List<Double> values) {
        if (values == null || values.size() != FaceSimilarity.DESCRIPTOR_SIZE) return null;
        double[] d = new double[values.size()];
        for (int i = 0; i < d.length; i++) {
            if (values.get(i) == null) return null;
            d[i] = values.get(i);
        }
        return d;
    }

    public Issued issue(String tenant, long device, long pk, List<Long> links, double[] face, long now) {
        if (pk <= 0) throw new Rejected("Colaborador não informado.");
        if (FaceSimilarity.normalizeStr(face) == null) throw new Rejected("Leitura do rosto inválida.");
        List<double[]> registered = faces.ofEmployee(pk);
        if (registered.isEmpty()) throw new Rejected("Colaborador sem rosto cadastrado.");
        if (FaceSimilarity.note(face, registered) > LIMIT) throw new Rejected("O rosto não confere com o cadastro.");
        Set<Long> pks = new LinkedHashSet<>();
        pks.add(pk);
        List<Long> others = new ArrayList<>();
        if (links != null) for (Long v : links) if (v != null && v > 0 && v != pk) others.add(v);
        if (!others.isEmpty()) pks.addAll(faces.samePerson(pk, others));
        long expires = now + VALIDITY_MS;
        StringBuilder list = new StringBuilder();
        for (Long p : pks) list.append(list.length() == 0 ? "" : ",").append(p);
        String body = "v1|" + tenant + "|" + device + "|" + expires + "|" + list;
        String token = b64(body.getBytes(StandardCharsets.UTF_8)) + "." + b64(hmac(body));
        return new Issued(token, expires, new ArrayList<>(pks));
    }

    /** pks the credential covers (empty = invalid, expired, of another device or of another tenant) */
    public static Set<Long> verify(String credential, String tenant, long device, long now) {
        Set<Long> out = new LinkedHashSet<>();
        if (credential == null || credential.length() > MAX_CREDENTIAL_LENGTH) return out;
        int p = credential.indexOf('.');
        if (p <= 0) return out;
        try {
            String body = new String(Base64.getUrlDecoder().decode(credential.substring(0, p)), StandardCharsets.UTF_8);
            byte[] sig = Base64.getUrlDecoder().decode(credential.substring(p + 1));
            if (!MessageDigest.isEqual(sig, hmac(body))) return out;
            String[] c = body.split("\\|", -1);
            if (c.length != 5
                    || !"v1".equals(c[0])
                    || !c[1].equals(tenant)
                    || Long.parseLong(c[2]) != device
                    || Long.parseLong(c[3]) < now) return out;
            for (String x : c[4].split(",")) if (!x.isEmpty()) out.add(Long.parseLong(x));
        } catch (RuntimeException e) {
            out.clear();
        }
        return out;
    }

    private static byte[] hmac(String s) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(SECRET, "HmacSHA256"));
            return m.doFinal(s.getBytes(StandardCharsets.UTF_8));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }
}

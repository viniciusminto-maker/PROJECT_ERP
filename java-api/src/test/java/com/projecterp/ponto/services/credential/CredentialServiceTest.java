package com.projecterp.ponto.services.credential;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.credential.FacesDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.credential.CredentialDTO;
import com.projecterp.ponto.dtos.credential.CredentialRequestDTO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Review N2: the short employee credential, issued only when the face matches the registration. */
class CredentialServiceTest {
    private static final long NOW = 1_800_000_000_000L;

    private static double[] face(long seed) {
        Random r = new Random(seed);
        double[] d = new double[128];
        for (int i = 0; i < 128; i++) d[i] = r.nextGaussian();
        return d;
    }

    private static double[] similar(double[] base, double noise, long seed) {
        Random r = new Random(seed);
        double[] d = base.clone();
        for (int i = 0; i < 128; i++) d[i] += r.nextGaussian() * noise;
        return d;
    }

    private final double[] john = face(1);
    private final FacesDAO faces = mock(FacesDAO.class);
    private final CompanyScopeDAO scopeDao = mock(CompanyScopeDAO.class);
    private final CredentialService cases = new CredentialService(faces, new CompanyScopeService(scopeDao));

    @BeforeEach
    void registrations() {
        when(faces.ofEmployee(anyLong())).thenReturn(List.of());
        when(faces.ofEmployee(10L)).thenReturn(List.of(john, similar(john, 0.01, 2), similar(john, 0.01, 3)));
        when(faces.samePerson(anyLong(), anyList()))
                .thenAnswer(a -> ((List<?>) a.getArgument(1)).contains(11L) ? Set.of(11L) : Set.of());
    }

    private static CredentialsDTO device(List<Integer> companies) {
        return new CredentialsDTO(
                null, null, "device:x", "acme", "s", companies, false, true, 7L, Set.of(), Set.of(), "1.1.1.1");
    }

    private static List<Double> boxed(double[] d) {
        List<Double> l = new ArrayList<>();
        for (double x : d) l.add(x);
        return l;
    }

    @Test
    void deviceAsksTheCredentialWithTheContractFields() {
        CredentialDTO c = cases.issueFor(
                device(null), new CredentialRequestDTO(10L, List.of(11L), boxed(similar(john, 0.01, 5))));
        assertEquals(List.of(10L, 11L), c.employeeIds());
        assertTrue(c.expiresAt() > System.currentTimeMillis());
        assertEquals(
                Set.of(10L, 11L), CredentialService.verify(c.credential(), "acme", 7, System.currentTimeMillis()));
    }

    @Test
    void deviceWithCompaniesOnlyReachesTheirEmployees() {
        when(scopeDao.countOutside(any(), any())).thenReturn(1);
        ForbiddenException e = assertThrows(
                ForbiddenException.class,
                () -> cases.issueFor(device(List.of(1)), new CredentialRequestDTO(10L, List.of(), boxed(john))));
        assertEquals("COMPANY_FORBIDDEN", e.getCode());
    }

    @Test
    void descriptorOfAnotherSizeIsAnInvalidReading() {
        CredentialService.Rejected e = assertThrows(
                CredentialService.Rejected.class,
                () -> cases.issueFor(device(null), new CredentialRequestDTO(10L, null, List.of(1.0, 2.0))));
        assertEquals("Leitura do rosto inválida.", e.getMessage());
    }

    @Test
    void matchingFaceGetsDeviceAndLinksCredential() {
        CredentialService.Issued e = cases.issue("acme", 7, 10, List.of(11L, 99L), similar(john, 0.01, 4), NOW);
        assertEquals(List.of(10L, 11L), e.pks(), "o duplo vínculo entra; o pk de outra pessoa não");
        assertEquals(Set.of(10L, 11L), CredentialService.verify(e.credential(), "acme", 7, NOW + 60_000));
        assertTrue(CredentialService.verify(e.credential(), "acme", 8, NOW).isEmpty(), "outro aparelho");
        assertTrue(CredentialService.verify(e.credential(), "empresa2", 7, NOW).isEmpty(), "outra base");
        assertTrue(
                CredentialService.verify(e.credential(), "acme", 7, NOW + CredentialService.VALIDITY_MS + 1)
                        .isEmpty(),
                "vencida");
    }

    @Test
    void otherFaceOrUnregisteredGetsNothing() {
        assertThrows(
                CredentialService.Rejected.class,
                () -> cases.issue("acme", 7, 10, List.of(), face(42), NOW),
                "rosto de outra pessoa");
        assertThrows(
                CredentialService.Rejected.class,
                () -> cases.issue("acme", 7, 12, List.of(), john, NOW),
                "sem rosto cadastrado");
        assertThrows(
                CredentialService.Rejected.class,
                () -> cases.issue("acme", 7, 10, List.of(), new double[3], NOW),
                "leitura inválida");
    }

    @Test
    void alteredCredentialIsInvalid() {
        String c = cases.issue("acme", 7, 10, List.of(), john, NOW).credential();
        String body = new String(java.util.Base64.getUrlDecoder().decode(c.substring(0, c.indexOf('.'))));
        String swapped = java.util.Base64.getUrlEncoder()
                        .withoutPadding()
                        .encodeToString(body.replace("|10", "|99").getBytes())
                + c.substring(c.indexOf('.'));
        assertTrue(
                CredentialService.verify(swapped, "acme", 7, NOW).isEmpty(), "trocar o pk invalida a assinatura");
        assertTrue(CredentialService.verify("lixo", "acme", 7, NOW).isEmpty());
        assertTrue(CredentialService.verify(null, "acme", 7, NOW).isEmpty());
    }
}

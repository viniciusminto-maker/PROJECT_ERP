package com.projecterp.ponto.services.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.documents.GeoDTO;
import com.projecterp.ponto.dtos.documents.SignRequestDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.face.FaceService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The app side of the documents (list, open, sign with the face check), DAOs and face service mocked. */
class AppDocumentsServiceTest {
    private final DocumentsDAO dao = mock(DocumentsDAO.class);
    private final FaceService faces = mock(FaceService.class);
    private final AppDocumentsService service = new AppDocumentsService(
            dao, new DocumentRenderService(), faces, new CompanyScopeService(mock(CompanyScopeDAO.class)));

    private static CredentialsDTO device(Set<Long> employees) {
        return new CredentialsDTO(
                null, null, "device:totem", "acme", "s", null, false, true, 3L, employees, Set.of(), "10.0.0.9");
    }

    private static DocumentsDAO.SignatureRow copy(int personId, String status) {
        return new DocumentsDAO.SignatureRow(
                11,
                personId,
                null,
                status,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                "Termo",
                "html",
                null,
                "<p>Texto</p>",
                null,
                null,
                null,
                null,
                null,
                "fim",
                "h",
                null,
                null,
                "ANA SILVA",
                10L,
                1,
                "EMPRESA",
                "12345678901");
    }

    private static List<Double> descriptor(double first) {
        List<Double> d = new ArrayList<>(Collections.nCopies(128, 0.0));
        d.set(0, first);
        d.set(1, 1.0);
        return d;
    }

    private static String dataUrl(String type, int size) {
        return "data:" + type + ";base64," + Base64.getEncoder().encodeToString(new byte[size]);
    }

    private static SignRequestDTO sign(int personId) {
        return new SignRequestDTO(
                personId, dataUrl("image/png", 500), dataUrl("image/jpeg", 3000), descriptor(0), null, null);
    }

    @Test
    void anotherEmployeesCopyIsRefused() {
        when(dao.signature(11)).thenReturn(copy(5, "pendente"));
        ForbiddenException e = assertThrows(ForbiddenException.class, () -> service.document(11, 6, device(null)));
        assertEquals("Este documento não é deste colaborador.", e.getMessage());
    }

    @Test
    void employeeCredentialIsRequired() {
        ForbiddenException e = assertThrows(ForbiddenException.class, () -> service.list(5, device(Set.of(9L))));
        assertEquals("EMPLOYEE_CREDENTIAL", e.getCode());
    }

    @Test
    void pendingHtmlShowsWhereToSign() {
        when(dao.signature(11)).thenReturn(copy(5, "pendente"));
        var d = service.document(11, 5, device(Set.of(5L)));
        assertEquals("pending", d.status());
        assertTrue(d.html().contains("Sua assinatura vai aqui, no fim do documento"));
        assertEquals("end", d.position().html());
        verify(dao).markSeen(11);
    }

    @Test
    void signRules() {
        when(dao.signature(11)).thenReturn(copy(5, "assinado"));
        assertEquals(
                "Este documento já foi assinado.",
                assertThrows(BusinessException.class, () -> service.sign(11, sign(5), device(null)))
                        .getMessage());
        when(dao.signature(11)).thenReturn(copy(5, "pendente"));
        SignRequestDTO noSignature =
                new SignRequestDTO(5, null, dataUrl("image/jpeg", 3000), descriptor(0), null, null);
        assertEquals(
                "Faça a assinatura no quadro.",
                assertThrows(BusinessException.class, () -> service.sign(11, noSignature, device(null)))
                        .getMessage());
        when(dao.faceDescriptors(5)).thenReturn(List.of());
        assertTrue(assertThrows(BusinessException.class, () -> service.sign(11, sign(5), device(null)))
                .getMessage()
                .startsWith("Este colaborador não tem rosto cadastrado"));
        verify(dao, never()).sign(any());
    }

    @Test
    void faceThatDoesNotMatchIsRefused() {
        when(dao.signature(11)).thenReturn(copy(5, "pendente"));
        List<Double> other = new ArrayList<>(Collections.nCopies(128, 0.0));
        other.set(5, 1.0);
        when(dao.faceDescriptors(5)).thenReturn(List.of(other.toString()));
        BusinessException e = assertThrows(BusinessException.class, () -> service.sign(11, sign(5), device(null)));
        assertTrue(e.getMessage().startsWith("O rosto da foto não confere com o cadastro ("), e.getMessage());
    }

    @Test
    void matchingFaceSigns() {
        when(dao.signature(11)).thenReturn(copy(5, "pendente"));
        when(dao.faceDescriptors(5)).thenReturn(List.of(descriptor(0).toString()));
        when(faces.othersFaces(5)).thenReturn(List.of());
        when(dao.sign(any())).thenReturn(1);
        var r = service.sign(11, sign(5), device(null));
        assertEquals(100.0, r.similarity());
        assertEquals("Documento assinado (100% de semelhança com o seu cadastro).", r.message());
    }

    @Test
    void helpers() {
        assertNull(AppDocumentsService.dataUrl("data:image/gif;base64,AAAA", "image/png"));
        assertEquals(3, AppDocumentsService.dataUrl("data:image/png;base64,AAAA", "image/png").length);
        assertEquals("-21.12346, -48.00000 (±13 m)", AppDocumentsService.geo(new GeoDTO(-21.123456, -48.0, 12.6)));
        assertNull(AppDocumentsService.geo(new GeoDTO(null, 1.0, null)));
        assertEquals("87.5", AppDocumentsService.percent(87.5));
        assertEquals("90", AppDocumentsService.percent(90.0));
    }

    @Test
    void closureTimeCardLooksLikeTheReport() {
        Map<String, Object> grid = Map.of(
                "colunas", List.of("HE 50%"),
                "colaborador", Map.of("nome", "ANA", "cracha", 10.0),
                "periodo", Map.of("ini", "2026-10-01", "fim", "2026-10-31"),
                "dias", List.of(Map.of("data", "2026-10-04", "diaSemana", "Domingo", "dsm", 0.0, "status", "folga")),
                "totais", List.of("01:00"));
        String html = ClosingPublicationService.timeCardHtml(grid, "EMPRESA X");
        assertTrue(html.contains("<span>01/10/2026 a 31/10/2026</span>"));
        assertTrue(html.contains("<tr class=\"fds st-folga\"><td><b>04/10</b></td><td class=\"esq\">Dom</td>"));
        assertTrue(html.contains("FOLGA / DSR"));
        assertTrue(html.contains("<small>Crachá</small><b>10</b>"));
        assertTrue(html.contains("<small>Folha</small><b>—</b>"));
        assertTrue(html.contains("<span>HE 50%</span><b>01:00</b>"));
    }
}

package com.projecterp.ponto.services.documents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.documents.DocumentSearchFilterDTO;
import com.projecterp.ponto.dtos.documents.PositionDTO;
import com.projecterp.ponto.dtos.documents.PublishRequestDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The document rules of the legacy DocumentsService, now without HTTP and without SQL (DAOs mocked). */
class DocumentsServiceTest {
    private final DocumentsDAO dao = mock(DocumentsDAO.class);
    private final CompanyScopeDAO scopeDao = mock(CompanyScopeDAO.class);
    private final DocumentRenderService render = new DocumentRenderService();
    private final DocumentsService service = new DocumentsService(
            dao, new DocumentConversionService(new HtmlSanitizer()), render, new CompanyScopeService(scopeDao));

    private static CredentialsDTO user(List<Integer> companies) {
        return new CredentialsDTO(
                1L,
                1L,
                "rh",
                "acme",
                "project_erp_new",
                companies,
                false,
                false,
                null,
                Set.of(),
                Set.of(),
                "10.0.0.1");
    }

    private static PublishRequestDTO html(String title, List<Integer> persons, String position) {
        return new PublishRequestDTO(
                title,
                null,
                persons,
                new PositionDTO(null, null, null, null, null, position),
                null,
                "<p>Olá {{ASSINATURA}}</p><script>x()</script>",
                null,
                null,
                null,
                null,
                null);
    }

    @Test
    void publishStoresTheCleanHtmlAndOneCopyPerEmployee() {
        when(dao.insertDocument(any())).thenReturn(42);
        var r = service.publish(html("  Termo  ", List.of(7, 7, 0, 8), "marker"), user(null));
        assertEquals(42, r.id());
        assertEquals(2, r.recipientCount());
        assertEquals("Documento publicado para 2 colaborador(es) assinarem no app.", r.message());
        ArgumentCaptor<DocumentsDAO.NewDocument> doc = ArgumentCaptor.forClass(DocumentsDAO.NewDocument.class);
        verify(dao).insertDocument(doc.capture());
        assertEquals("Termo", doc.getValue().title());
        assertEquals("html", doc.getValue().type());
        assertEquals("manual", doc.getValue().source());
        assertEquals("marcador", doc.getValue().htmlPosition());
        assertEquals("<p>Olá {{ASSINATURA}}</p>", doc.getValue().html());
        assertEquals("rh", doc.getValue().createdBy());
        verify(dao).insertSignature(42, 7, null);
        verify(dao).insertSignature(42, 8, null);
    }

    @Test
    void restrictedUserCannotPublishForAnotherCompany() {
        when(scopeDao.countOutside(any(), any())).thenReturn(1);
        ForbiddenException e = assertThrows(
                ForbiddenException.class, () -> service.publish(html("T", List.of(9), "end"), user(List.of(1))));
        assertEquals("Seu usuário não tem acesso a este colaborador (é de outra empresa).", e.getMessage());
        verify(dao, never()).insertDocument(any());
    }

    @Test
    void publishRules() {
        assertEquals(
                "Informe o título do documento.",
                assertThrows(BusinessException.class, () -> service.publish(html(" ", List.of(1), "end"), user(null)))
                        .getMessage());
        assertEquals(
                "Escolha pelo menos um colaborador.",
                assertThrows(BusinessException.class, () -> service.publish(html("T", List.of(), "end"), user(null)))
                        .getMessage());
    }

    @Test
    void pdfBoxDefaultsAndLimits() {
        assertEquals(0.6f, DocumentsService.fraction(null, 0.6));
        assertEquals(1f, DocumentsService.fraction(3.0, 0.6));
        assertEquals(0f, DocumentsService.fraction(-1.0, 0.6));
        assertEquals(0.85f, DocumentsService.fraction(Double.NaN, 0.85));
    }

    @Test
    void restrictedUserSeesOnlyDocumentsOfHisCompanies() {
        when(dao.scope(5, List.of(1))).thenReturn(new DocumentsDAO.Scope(3, 0));
        assertThrows(NotFoundException.class, () -> service.detail(5, user(List.of(1))));
        when(dao.scope(6, List.of(1))).thenReturn(new DocumentsDAO.Scope(3, 2));
        assertThrows(ForbiddenException.class, () -> service.archive(6, user(List.of(1))));
        verify(dao, never()).archive(anyInt());
    }

    @Test
    void signedDocumentIsNotDeleted() {
        when(dao.lockDocument(3)).thenReturn(true);
        when(dao.signedCount(3)).thenReturn(2);
        BusinessException e = assertThrows(BusinessException.class, () -> service.delete(3, user(null)));
        assertTrue(e.getMessage().startsWith("Este documento já tem 2 assinatura(s)"));
        verify(dao, never()).deleteDocument(anyInt());
        when(dao.lockDocument(4)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.delete(4, user(null)));
        when(dao.lockDocument(5)).thenReturn(true);
        assertEquals("Documento excluído.", service.delete(5, user(null)).message());
        verify(dao).deleteDocument(eq(5));
    }

    @Test
    void searchFilterAsBefore() {
        var f = DocumentsService.searchFilter(new DocumentSearchFilterDTO(
                " joão ", 1, null, null, "férias", "pending", "closure", "2026-02-30", "2026-03-31"));
        assertNull(f.personDigits());
        assertEquals("JOAO", f.personName());
        assertEquals("FERIAS", f.documentTitle());
        assertEquals(Boolean.FALSE, f.signed());
        assertEquals("fechamento", f.source());
        assertNull(f.from()); // a day that does not exist: no filter
        assertEquals(LocalDate.of(2026, 3, 31), f.to());
        var badge = DocumentsService.searchFilter(
                new DocumentSearchFilterDTO("123", null, null, null, null, "", "", null, null));
        assertEquals("123", badge.personDigits());
        assertNull(badge.signed());
        assertNull(badge.source());
    }
}

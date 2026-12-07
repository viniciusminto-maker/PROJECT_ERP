package com.projecterp.ponto.services.messages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.messages.MessagesDAO;
import com.projecterp.ponto.dtos.messages.MessageSaveDTO;
import com.projecterp.ponto.enums.MessageMode;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The app message rules of the legacy MessagesController/MessagesService (DAO mocked). */
class MessagesServiceTest {
    private final MessagesDAO dao = mock(MessagesDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final MessagesService service = new MessagesService(dao, scope);

    private static CredentialsDTO who(List<Integer> companies) {
        return new CredentialsDTO(
                1L, 1L, "rh", "acme", "project_erp_new", companies, false, false, null, Set.of(), Set.of(), "ip");
    }

    @Test
    void durationIsClampedAndInvalidDatesAreOpen() {
        assertEquals(10, MessagesService.duration(null));
        assertEquals(10, MessagesService.duration(0));
        assertEquals(3, MessagesService.duration(1));
        assertEquals(120, MessagesService.duration(500));
        assertNull(DateUtils.parseIsoOrNull("2026-13-40"));
        assertNull(DateUtils.parseIsoOrNull("18/11/2026"));
        assertEquals(LocalDate.of(2026, 11, 18), DateUtils.parseIsoOrNull("2026-11-18"));
    }

    @Test
    void createKeepsTheLegacyRules() {
        when(dao.personCompany(5)).thenReturn(new MessagesDAO.PersonCompany(true, 2));
        assertEquals(
                "Escreva a mensagem.",
                assertThrows(
                                BusinessException.class,
                                () -> service.create(5, new MessageSaveDTO("  ", null, null, null, null), who(null)))
                        .getMessage());
        assertEquals(
                "A data inicial não pode ser maior que a final.",
                assertThrows(
                                BusinessException.class,
                                () -> service.create(
                                        5,
                                        new MessageSaveDTO("Oi", MessageMode.ONCE, "2026-12-02", "2026-12-01", 5),
                                        who(null)))
                        .getMessage());
        when(dao.insert(anyInt(), any(), any(), any(), any(), any(), anyInt()))
                .thenReturn(
                        new MessagesDAO.MessageRow(1, 5, "Oi", "uma_vez", null, null, true, null, "rh", null, 0, 5));
        var r = service.create(5, new MessageSaveDTO("Oi", MessageMode.ONCE, null, null, 5), who(null));
        assertEquals(MessageMode.ONCE, r.item().mode());
        verify(dao).insert(5, "Oi", "uma_vez", null, null, "rh", 5);
    }

    @Test
    void personOutsideTheCompaniesAndMissingMessages() {
        when(dao.personCompany(5)).thenReturn(new MessagesDAO.PersonCompany(true, 3));
        assertThrows(ForbiddenException.class, () -> service.ofPerson(5, who(List.of(2))));
        when(dao.personCompany(6)).thenReturn(new MessagesDAO.PersonCompany(false, null));
        assertThrows(NotFoundException.class, () -> service.ofPerson(6, who(null)));
        when(dao.personOf(9)).thenReturn(null);
        assertEquals(
                "Mensagem não encontrada.",
                assertThrows(NotFoundException.class, () -> service.deactivate(9, who(null)))
                        .getMessage());
        verify(dao, never()).deactivate(9);
    }

    @Test
    void appChecksTheEmployeeCredentialFirst() {
        CredentialsDTO device = who(null);
        doThrow(new ForbiddenException("x", "EMPLOYEE_CREDENTIAL")).when(scope).checkEmployee(eq(device), eq(5));
        assertThrows(ForbiddenException.class, () -> service.activeForApp(5, device));
        verify(dao, never()).activeForApp(anyInt(), any());
    }
}

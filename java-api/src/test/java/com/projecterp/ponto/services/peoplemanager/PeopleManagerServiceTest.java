package com.projecterp.ponto.services.peoplemanager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.peoplemanager.PeopleManagerDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.peoplemanager.ManagerGrantDTO;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.UnauthorizedException;
import com.projecterp.ponto.model.PeopleManagerGrant;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** People manager: the grant needs the face checked by the server, and every use checks the grant again. */
class PeopleManagerServiceTest {
    private final PeopleManagerDAO dao = mock(PeopleManagerDAO.class);
    private final PeopleManagerService service =
            new PeopleManagerService(dao, new CompanyScopeService(mock(CompanyScopeDAO.class)));

    private static CredentialsDTO device(Set<Long> employees, List<Integer> companies) {
        return new CredentialsDTO(
                null, null, "device:x", "acme", "s", companies, false, true, 7L, employees, Set.of(), "ip");
    }

    @Test
    void grantNeedsTheEmployeeCredentialOfTheManager() {
        ForbiddenException e =
                assertThrows(ForbiddenException.class, () -> service.allow(10, device(Set.of(11L), null)));
        assertEquals("EMPLOYEE_CREDENTIAL_REQUIRED", e.getCode());
        assertThrows(ForbiddenException.class, () -> service.allow(10, device(null, null)), "aviso mode, no header");
        when(dao.activeManagerName(10)).thenReturn(null);
        assertEquals(
                "NOT_A_PEOPLE_MANAGER",
                assertThrows(ForbiddenException.class, () -> service.allow(10, device(Set.of(10L), null)))
                        .getCode());
    }

    @Test
    void grantOfAnActiveManagerLastsSevenDays() {
        when(dao.activeManagerName(10)).thenReturn("JOANA");
        // the expiry is now() + 7 days by the database clock (as before); the answer carries the stored value
        var stored = java.time.LocalDateTime.of(2026, 11, 30, 14, 5, 0, 123_456_000);
        when(dao.saveGrant(anyString(), anyString(), anyString(), any(), anyLong(), eq(7)))
                .thenReturn(stored);
        ManagerGrantDTO g = service.allow(10, device(Set.of(10L), List.of(1)));
        assertTrue(g.grant().startsWith("fcg_"));
        assertEquals("JOANA", g.name());
        assertEquals(stored, g.expiresAt());
        verify(dao)
                .saveGrant(anyString(), eq("gestor de pessoas JOANA"), eq("acme"), eq(List.of(1)), eq(10L), eq(7));
    }

    @Test
    void everyUseChecksTheGrantAgain() {
        when(dao.findGrant(anyString())).thenReturn(null);
        ApiErrorException e = assertThrows(UnauthorizedException.class, () -> service.verify("x", "acme"));
        assertTrue(PeopleManagerService.isGrantError(e));
        when(dao.findGrant(anyString()))
                .thenReturn(new PeopleManagerGrant("gestor de pessoas JOANA", "acme", null, 10L, true, false));
        when(dao.activeManagerName(anyLong())).thenReturn(null);
        assertEquals(
                "Não é mais gestor de pessoas (ou está desligado).",
                assertThrows(ForbiddenException.class, () -> service.verify("x", "acme"))
                        .getMessage());
        assertEquals(
                "Autorização de outra base.",
                assertThrows(ForbiddenException.class, () -> service.verify("x", "empresa2"))
                        .getMessage());
    }

    @Test
    void grantOnlyReachesItsCompanies() {
        PeopleManagerGrant g = new PeopleManagerGrant("rh", "acme", List.of(1), null, true, true);
        assertThrows(
                ForbiddenException.class,
                () -> PeopleManagerService.checkCovered(g, new PeopleManagerDAO.EmployeeRow(2)));
        PeopleManagerService.checkCovered(g, new PeopleManagerDAO.EmployeeRow(1));
    }
}

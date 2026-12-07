package com.projecterp.ponto.services.users;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.auth.TenantDirectoryDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.users.UserCreateDTO;
import com.projecterp.ponto.dtos.users.UserCreatedDTO;
import com.projecterp.ponto.dtos.users.UserUpdateDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.auth.PasswordService;
import com.projecterp.ponto.services.auth.SessionService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Who manages whom (administrator, tenant user, restricted user), with the DAOs mocked. */
class UsersServiceTest {
    private final UsersDAO users = mock(UsersDAO.class);
    private final TenantDirectoryDAO tenants = mock(TenantDirectoryDAO.class);
    private final SessionService sessions = mock(SessionService.class);
    private final PasswordService passwords = mock(PasswordService.class);
    private final UsersService service = new UsersService(users, tenants, sessions, passwords);

    private static CredentialsDTO who(boolean master, List<Integer> companies) {
        return new CredentialsDTO(
                1L, 1L, "gestor", "acme", "s", companies, master, false, null, Set.of(), Set.of(), "1.1.1.1");
    }

    private static UsersDAO.UserRow row(int id, String login, String tenant, boolean master, boolean manage) {
        return new UsersDAO.UserRow(
                id, login, tenant, true, master, manage, "h", false, null, null, null, LocalDateTime.now(), null, null);
    }

    @BeforeEach
    void defaults() {
        when(tenants.exists("acme")).thenReturn(true);
        when(tenants.exists("empresa2")).thenReturn(true);
        when(users.insert(anyString(), any(), any(), anyString(), anyBoolean(), anyBoolean()))
                .thenReturn(9);
    }

    @Test
    void onlyAnAdministratorCreatesAnAdministrator() {
        ForbiddenException e = assertThrows(
                ForbiddenException.class,
                () -> service.create(new UserCreateDTO("novo", null, null, true, null, null), who(false, null)));
        assertEquals("Somente administradores criam ou alteram administradores.", e.getMessage());
    }

    @Test
    void tenantUserCreatesOnlyInItsOwnTenant() {
        UserCreatedDTO r = service.create(
                new UserCreateDTO("Novo.User", "empresa2", null, null, true, List.of()), who(false, null));
        assertEquals("novo.user", r.login());
        verify(users).insert(eq("novo.user"), any(), any(), eq("acme"), eq(false), eq(false));
        assertEquals(12, r.password().length()); // generated, temporary
    }

    @Test
    void restrictedUserOnlyReleasesItsCompaniesAndAtLeastOne() {
        assertThrows(
                ForbiddenException.class,
                () -> service.create(
                        new UserCreateDTO("a.b", null, null, null, null, List.of()), who(false, List.of(1))));
        assertThrows(
                ForbiddenException.class,
                () -> service.create(
                        new UserCreateDTO("a.b", null, null, null, null, List.of(2)), who(false, List.of(1))));
        assertDoesNotThrow(() -> service.create(
                new UserCreateDTO("a.b", null, null, null, null, List.of(1, 1, 0)), who(false, List.of(1))));
        verify(users).replaceCompanies(9, "acme", List.of(1));
    }

    @Test
    void invalidLoginOrRepeatedLogin() {
        assertThrows(
                BusinessException.class,
                () -> service.create(new UserCreateDTO("ab", null, null, null, null, null), who(true, null)));
        when(users.existsByLogin("jose")).thenReturn(true);
        assertThrows(
                ConflictException.class,
                () -> service.create(new UserCreateDTO("jose", "acme", null, null, null, null), who(true, null)));
    }

    @Test
    void managerDoesNotTouchAnotherManagerNorAnotherTenant() {
        when(users.byId(3)).thenReturn(row(3, "outro", "acme", false, true));
        when(users.byId(4)).thenReturn(row(4, "x", "empresa2", false, false));
        when(users.companiesIn(3, "acme")).thenReturn(List.of());
        when(users.companiesIn(4, "empresa2")).thenReturn(List.of());
        UserUpdateDTO body = new UserUpdateDTO(null, null, null, List.of());
        assertEquals(
                "Somente administradores alteram quem gerencia usuários.",
                assertThrows(ForbiddenException.class, () -> service.update(3, body, who(false, null)))
                        .getMessage());
        assertEquals(
                "Usuário de outra base.",
                assertThrows(ForbiddenException.class, () -> service.update(4, body, who(false, null)))
                        .getMessage());
        verify(sessions, never()).revokeAllOf(anyString());
    }

    @Test
    void adminCannotLoseTheMasterFlagNorBeDeactivated() {
        when(users.byId(1)).thenReturn(row(1, "admin", "acme", true, false));
        when(users.companiesIn(1, "acme")).thenReturn(List.of());
        assertThrows(
                BusinessException.class,
                () -> service.update(1, new UserUpdateDTO(null, false, null, null), who(true, null)));
        assertThrows(BusinessException.class, () -> service.deactivate(1, who(true, null)));
    }

    @Test
    void changingAUserEndsItsSessions() {
        when(users.byId(6)).thenReturn(row(6, "maria", "acme", false, false));
        when(users.companiesIn(6, "acme")).thenReturn(List.of(1));
        assertEquals(
                "Acesso liberado a 1 empresa(s) da base.",
                service.update(6, new UserUpdateDTO(null, null, null, List.of(1)), who(true, null))
                        .message());
        verify(sessions).revokeAllOf("maria");
        assertEquals(List.of(), UsersService.validCompanies(null));
    }
}

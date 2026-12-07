package com.projecterp.ponto.services.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.auth.TenantDirectoryDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.auth.ChangePasswordRequestDTO;
import com.projecterp.ponto.dtos.auth.LoginRequestDTO;
import com.projecterp.ponto.dtos.auth.SessionResponseDTO;
import com.projecterp.ponto.dtos.auth.TenantInfo;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.TooManyRequestsException;
import com.projecterp.ponto.exceptions.UnauthorizedException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.Passwords;
import com.projecterp.ponto.services.users.ApiAddressService;
import com.projecterp.ponto.utils.HashUtils;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Login, login lock, second factor and the own password change (DAOs mocked, no database). */
class AuthServiceTest {
    private static final String PASSWORD = "Certa#Senha1";
    private static final String HASH = HashUtils.sha256Hex(PASSWORD); // old format: still accepted

    private final UsersDAO users = mock(UsersDAO.class);
    private final TenantDirectoryDAO tenants = mock(TenantDirectoryDAO.class);
    private final SessionService sessions = mock(SessionService.class);
    private final LoginAttemptsService attempts = mock(LoginAttemptsService.class);
    private final MfaService mfa = mock(MfaService.class);
    private final PasswordService passwords = mock(PasswordService.class);
    private final AuthService auth =
            new AuthService(users, tenants, sessions, attempts, mfa, passwords, mock(ApiAddressService.class));

    private static UsersDAO.UserRow user(boolean master, boolean withMfa) {
        return new UsersDAO.UserRow(
                5,
                "rh",
                "acme",
                true,
                master,
                false,
                HASH,
                withMfa,
                "seg",
                null,
                10L,
                LocalDateTime.now(),
                null,
                null);
    }

    @BeforeEach
    void defaults() {
        when(tenants.find("acme")).thenReturn(new TenantInfo("acme", "Acme"));
        when(tenants.find("empresa2")).thenReturn(new TenantInfo("empresa2", "Empresa 2"));
        when(tenants.exists("empresa2")).thenReturn(true);
        when(sessions.create(anyString(), anyString()))
                .thenAnswer(a -> new SessionService.IssuedSession("tk", "rf", 86_400_000L));
    }

    @Test
    void missingUserOrPasswordIs400() {
        InvalidRequestException e = assertThrows(
                InvalidRequestException.class, () -> auth.login(new LoginRequestDTO(" ", "", null, null), "1.1.1.1"));
        assertEquals("usuário e senha obrigatórios", e.getMessage());
    }

    @Test
    void lockedKeyIs429WithTheMinutes() {
        when(attempts.minutesBlocked(any())).thenReturn(7);
        TooManyRequestsException e = assertThrows(
                TooManyRequestsException.class,
                () -> auth.login(new LoginRequestDTO("rh", PASSWORD, null, null), "1.1.1.1"));
        assertEquals("Muitas tentativas erradas. Tente de novo em 7 minuto(s).", e.getMessage());
    }

    @Test
    void wrongPasswordCountsAFailureOnTheThreeKeys() {
        when(users.activeByLogin("rh")).thenReturn(user(false, false));
        UnauthorizedException e = assertThrows(
                UnauthorizedException.class,
                () -> auth.login(new LoginRequestDTO("rh", "errada", null, null), "1.1.1.1"));
        assertEquals("INVALID_CREDENTIALS", e.getCode());
        verify(attempts).registerFailure(Set.of("u:1.1.1.1:rh", "ip:1.1.1.1", "login:rh"));
        assertEquals(
                Map.of("u:1.1.1.1:rh", 5, "ip:1.1.1.1", 30, "login:rh", 10), AuthService.loginKeys("RH", "1.1.1.1"));
    }

    @Test
    void withMfaThePasswordAloneDoesNotEnter() {
        when(users.activeByLogin("rh")).thenReturn(user(false, true));
        ApiErrorException e = assertThrows(
                UnauthorizedException.class,
                () -> auth.login(new LoginRequestDTO("rh", PASSWORD, null, null), "1.1.1.1"));
        assertEquals("MFA_CODE_REQUIRED", e.getCode());
        when(mfa.useCode(anyInt(), any(), eq("123456"), anyLong())).thenReturn(false);
        e = assertThrows(
                UnauthorizedException.class,
                () -> auth.login(new LoginRequestDTO("rh", PASSWORD, null, "123456"), "1.1.1.1"));
        assertEquals("MFA_CODE_INVALID", e.getCode());
        verify(sessions, never()).create(anyString(), anyString());
    }

    @Test
    void rightLoginCreatesTheSessionAndAMasterMayAskAnotherTenant() {
        when(users.activeByLogin("rh")).thenReturn(user(true, false));
        SessionResponseDTO s = auth.login(new LoginRequestDTO("rh", PASSWORD, "empresa2", null), "1.1.1.1");
        assertEquals("tk", s.token());
        assertEquals("empresa2", s.tenant());
        assertEquals("Empresa 2", s.companyName());
        assertFalse(s.passwordExpired());
        verify(attempts).clear("u:1.1.1.1:rh");
        verify(attempts).clear("login:rh");
        verify(users).touchLastLogin(5);
        assertNull(s.withoutTokens().token());
    }

    @Test
    void nonMasterIgnoresTheTenantHint() {
        when(users.activeByLogin("rh")).thenReturn(user(false, false));
        assertEquals(
                "acme",
                auth.login(new LoginRequestDTO("rh", PASSWORD, "empresa2", null), "1.1.1.1")
                        .tenant());
    }

    private static CredentialsDTO session() {
        return new CredentialsDTO(
                1L, 5L, "rh", "acme", "s", null, false, false, null, Set.of(), Set.of(), "1.1.1.1");
    }

    @Test
    void ownPasswordFollowsThePolicyAndTheHistory() {
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> auth.changePassword(session(), new ChangePasswordRequestDTO(PASSWORD, "fraca"), "ip", "tk"));
        assertTrue(e.getMessage().startsWith("A senha precisa"));
        e = assertThrows(
                BusinessException.class,
                () -> auth.changePassword(session(), new ChangePasswordRequestDTO(PASSWORD, PASSWORD), "ip", "tk"));
        assertEquals("A nova senha é igual à atual.", e.getMessage());
        when(users.activeByLogin("rh")).thenReturn(user(false, false));
        when(passwords.reused(eq(5), any(), any())).thenReturn(true);
        e = assertThrows(
                BusinessException.class,
                () -> auth.changePassword(
                        session(), new ChangePasswordRequestDTO(PASSWORD, "Outra#Senha2"), "ip", "tk"));
        assertTrue(e.getMessage().startsWith("Essa senha já foi usada"));
    }

    @Test
    void ownPasswordChangeEndsTheOtherSessions() {
        when(users.activeByLogin("rh")).thenReturn(user(false, false));
        when(users.changeOwnPassword(eq(5), any(), any(), eq(HASH))).thenReturn(true);
        auth.changePassword(session(), new ChangePasswordRequestDTO(PASSWORD, "Outra#Senha2"), "ip", "tk");
        verify(passwords).storePrevious(5, HASH);
        verify(sessions).revokeOthersOf("rh", "tk");
        assertTrue(Passwords.verify(PASSWORD, HASH));
    }
}

package com.projecterp.ponto.services.auth;

import com.projecterp.ponto.dao.auth.TenantDirectoryDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.auth.ChangePasswordRequestDTO;
import com.projecterp.ponto.dtos.auth.LoginRequestDTO;
import com.projecterp.ponto.dtos.auth.MeDTO;
import com.projecterp.ponto.dtos.auth.SessionResponseDTO;
import com.projecterp.ponto.dtos.auth.TenantInfo;
import com.projecterp.ponto.dtos.auth.TokensDTO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.exceptions.UnauthorizedException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.PasswordPolicy;
import com.projecterp.ponto.security.Passwords;
import com.projecterp.ponto.services.users.ApiAddressService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Login, refresh, logout, "who am I", tenant switch (master) and the user's own password change. Login protection:
 * failures lock the key for 15 minutes (LoginAttemptsService): 5 from the same IP + user, 30 from the same IP and 10 of
 * the same user from anywhere (changing the IP does not help).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {
    static final int LOCK_IP_USER = 5;
    static final int LOCK_IP = 30;
    static final int LOCK_USER = 10;
    static final String DEVICE_LOGIN_PREFIX = "device:";

    private final UsersDAO users;
    private final TenantDirectoryDAO tenants;
    private final SessionService sessions;
    private final LoginAttemptsService attempts;
    private final MfaService mfa;
    private final PasswordService passwords;
    private final ApiAddressService address;

    /* ---------------------------------------------------------------- login */
    @Transactional(transactionManager = "masterTransactionManager", noRollbackFor = RuntimeException.class)
    public SessionResponseDTO login(LoginRequestDTO body, String ip) {
        String username = trim(body.username());
        String password = body.password() == null ? "" : body.password();
        if (username.isEmpty() || password.isEmpty())
            throw new InvalidRequestException("usuário e senha obrigatórios", "CREDENTIALS_REQUIRED");
        Map<String, Integer> keys = loginKeys(username, ip);
        int minutes = attempts.minutesBlocked(keys);
        if (minutes > 0) throw PasswordService.tooManyAttempts(minutes);
        UsersDAO.UserRow user = checkPassword(username, password, keys, ip);
        checkSecondFactor(user, trim(body.code()), keys, ip);
        clearFailures(keys);
        upgradeOldHash(user, password);
        TenantInfo tenant = loginTenant(user, trim(body.tenantHint()));
        users.touchLastLogin(user.id());
        SessionService.IssuedSession s = sessions.create(user.login(), tenant.id());
        return new SessionResponseDTO(
                s.token(),
                s.refreshToken(),
                s.expiresIn(),
                tenant.id(),
                tenant.label(),
                user.login(),
                user.master(),
                PasswordPolicy.expired(user.passwordChangedAt()));
    }

    static Map<String, Integer> loginKeys(String username, String ip) {
        String lower = username.toLowerCase(Locale.ROOT);
        Map<String, Integer> keys = new LinkedHashMap<>();
        keys.put("u:" + ip + ":" + lower, LOCK_IP_USER);
        keys.put("ip:" + ip, LOCK_IP);
        keys.put("login:" + lower, LOCK_USER);
        return keys;
    }

    private UsersDAO.UserRow checkPassword(String username, String password, Map<String, Integer> keys, String ip) {
        UsersDAO.UserRow user = users.activeByLogin(username);
        if (user == null || !Passwords.verify(password, user.passwordHash())) {
            attempts.registerFailure(keys.keySet());
            log.warn("Login failed for {} from {}", username, ip);
            throw new UnauthorizedException("usuário ou senha inválidos", "INVALID_CREDENTIALS");
        }
        return user;
    }

    /** with the authenticator on, the password alone does not enter */
    private void checkSecondFactor(UsersDAO.UserRow user, String code, Map<String, Integer> keys, String ip) {
        if (!user.mfa()) return;
        if (code.isEmpty())
            throw new UnauthorizedException(
                    "Digite o código de 6 dígitos do aplicativo autenticador.", "MFA_CODE_REQUIRED");
        if (!mfa.useCode(user.id(), user.mfaSecret(), code, user.mfaStep())) {
            attempts.registerFailure(keys.keySet());
            log.warn("Wrong MFA code for {} from {}", user.login(), ip);
            throw new UnauthorizedException("Código do autenticador inválido.", "MFA_CODE_INVALID");
        }
    }

    /** a right login clears the IP + user and the user keys (the IP key keeps counting other users) */
    private void clearFailures(Map<String, Integer> keys) {
        List<String> k = List.copyOf(keys.keySet());
        attempts.clear(k.get(0));
        attempts.clear(k.get(2));
    }

    /** a password still in an old format (sha256 without salt, PBKDF2) is rewritten now that it was checked */
    private void upgradeOldHash(UsersDAO.UserRow user, String password) {
        if (!Passwords.isLegacy(user.passwordHash())) return;
        try {
            users.rehashPassword(user.id(), Passwords.hash(password), Passwords.off(password), user.passwordHash());
        } catch (RuntimeException e) {
            log.warn(
                    "Password of {} not rewritten: {}",
                    user.login(),
                    e.getClass().getSimpleName());
        }
    }

    /** the user's tenant; a master may ask another existing one */
    private TenantInfo loginTenant(UsersDAO.UserRow user, String hint) {
        String id = user.tenant();
        if (user.master() && !hint.isEmpty() && tenants.exists(hint)) id = hint;
        TenantInfo tenant = tenants.find(id);
        if (tenant == null) throw new IllegalStateException("tenant of the user is not configured: " + id);
        return tenant;
    }

    /* ---------------------------------------------------------------- refresh / logout */
    /** a new pair for the refresh token; empty = invalid or expired (401, the panel also loses its cookies) */
    public Optional<TokensDTO> refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank())
            throw new InvalidRequestException("refreshToken obrigatório", "REFRESH_TOKEN_REQUIRED");
        SessionService.IssuedSession s = sessions.renew(refreshToken.trim());
        return s == null ? Optional.empty() : Optional.of(new TokensDTO(s.token(), s.refreshToken(), s.expiresIn()));
    }

    public void logout(String token) {
        sessions.revoke(token);
    }

    /* ---------------------------------------------------------------- who am I */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public MeDTO me(CredentialsDTO who, String host, String protocol) {
        TenantInfo tenant = tenants.find(who.tenant());
        String companyName =
                tenant != null && tenant.label() != null && !tenant.label().isEmpty() ? tenant.label() : who.tenant();
        if (who.device()) {
            String name = who.login().startsWith(DEVICE_LOGIN_PREFIX)
                    ? who.login().substring(DEVICE_LOGIN_PREFIX.length())
                    : who.login();
            return new MeDTO(
                    who.tenant(),
                    companyName,
                    who.login(),
                    true,
                    false,
                    false,
                    name,
                    who.companyIds(),
                    false,
                    address.publicHttpsBase(host, protocol),
                    null);
        }
        UsersDAO.UserRow user = users.activeById(who.userId().intValue());
        boolean expired = user == null || PasswordPolicy.expired(user.passwordChangedAt());
        boolean manage = who.master() || user != null && user.manageUsers();
        return new MeDTO(
                who.tenant(),
                companyName,
                who.login(),
                false,
                who.master(),
                expired,
                null,
                who.companyIds(),
                manage,
                null,
                who.master() ? tenants.list() : null);
    }

    /* ---------------------------------------------------------------- tenant switch (master) */
    public SessionResponseDTO switchTenant(CredentialsDTO who, String tenantId, String currentToken) {
        TenantInfo tenant = tenants.find(trim(tenantId));
        if (tenant == null) throw new NotFoundException("Base não encontrada.");
        SessionService.IssuedSession s = sessions.create(who.login(), tenant.id());
        sessions.revoke(currentToken);
        log.info("Master {} switched to tenant {}", who.login(), tenant.id());
        return new SessionResponseDTO(
                s.token(), s.refreshToken(), s.expiresIn(), tenant.id(), tenant.label(), who.login(), true, false);
    }

    /* ---------------------------------------------------------------- own password */
    @Transactional(transactionManager = "masterTransactionManager", noRollbackFor = BusinessException.class)
    public MessageDTO changePassword(CredentialsDTO who, ChangePasswordRequestDTO body, String ip, String token) {
        String current = body.currentPassword() == null ? "" : body.currentPassword();
        String next = body.newPassword() == null ? "" : body.newPassword();
        validateNewPassword(current, next);
        Map<String, Integer> keys = new LinkedHashMap<>();
        keys.put("senha:" + ip + ":" + who.login(), LOCK_IP_USER);
        keys.put("senha:" + who.login(), LOCK_USER);
        int minutes = attempts.minutesBlocked(keys);
        if (minutes != 0) throw PasswordService.tooManyAttempts(minutes);
        UsersDAO.UserRow user = users.activeByLogin(who.login());
        if (user == null || !Passwords.verify(current, user.passwordHash())) {
            attempts.registerFailure(keys.keySet());
            throw new BusinessException("Senha atual incorreta.");
        }
        if (passwords.reused(user.id(), user.passwordHash(), next))
            throw new BusinessException(
                    "Essa senha já foi usada. Escolha uma diferente das " + PasswordPolicy.HISTORY + " últimas.");
        if (!users.changeOwnPassword(user.id(), Passwords.hash(next), Passwords.off(next), user.passwordHash()))
            throw new ConflictException("A senha foi alterada em outro lugar. Tente de novo.", "PASSWORD_CHANGED");
        passwords.storePrevious(user.id(), user.passwordHash());
        sessions.revokeOthersOf(who.login(), token);
        log.info("Password changed by {} from {}", who.login(), ip);
        return new MessageDTO("Senha alterada. As outras sessões abertas deste usuário foram encerradas.");
    }

    private void validateNewPassword(String current, String next) {
        if (PasswordPolicy.problem(next) != null) throw new BusinessException(PasswordPolicy.RULE);
        if (next.equals(current)) throw new BusinessException("A nova senha é igual à atual.");
        if (passwords.isDefault(next)) throw new BusinessException("Essa senha é a padrão e não pode ser usada.");
    }

    /** the trim of the legacy API (JS: also the no-break space) */
    private static String trim(String s) {
        return com.projecterp.ponto.utils.TextUtils.trimSpacesOrEmpty(s);
    }
}

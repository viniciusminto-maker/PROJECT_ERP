package com.projecterp.ponto.services.auth;

import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.auth.MfaSecretDTO;
import com.projecterp.ponto.dtos.auth.MfaStatusDTO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.exceptions.UnauthorizedException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.Mfa;
import com.projecterp.ponto.security.Passwords;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Second factor (TOTP, security/Mfa). The user turns it on (password + a code of the app) and off (password + code); the
 * master turns it off for someone who lost the phone (that person enrolls again). A code is accepted only once: the step
 * used is stored and only a newer one passes, even with simultaneous logins.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MfaService {
    static final String ISSUER = "PROJECT_ERP";

    private final UsersDAO users;
    private final SessionService sessions;

    /** checks the code against the user's secret and stores the step used; false = wrong or already used */
    public boolean useCode(int userId, String encryptedSecret, String code, Long lastStep) {
        String secret = Mfa.decrypt(encryptedSecret);
        if (secret == null) return false;
        long step = Mfa.verify(secret, code == null ? "" : code.trim(), lastStep == null ? -1 : lastStep);
        return step >= 0 && users.useMfaStep(userId, step);
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public MfaStatusDTO status(CredentialsDTO who) {
        UsersDAO.UserRow u = users.activeById(who.userId().intValue());
        return new MfaStatusDTO(u != null && u.mfa(), who.master() && Mfa.requiredForMaster());
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public MfaSecretDTO start(CredentialsDTO who, String password) {
        UsersDAO.UserRow u = activeUser(who);
        if (u.mfa()) throw new BusinessException("O autenticador já está ligado. Desligue antes de cadastrar outro.");
        if (!Passwords.verify(nullToEmpty(password), u.passwordHash())) throw new BusinessException("Senha incorreta.");
        String secret = Mfa.newSecret();
        users.setPendingMfa(u.id(), Mfa.encrypt(secret));
        return new MfaSecretDTO(secret, Mfa.uri(ISSUER, u.login(), secret));
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO activate(CredentialsDTO who, String code) {
        UsersDAO.UserRow u = activeUser(who);
        String secret = Mfa.decrypt(u.mfaPending());
        if (secret == null) throw new BusinessException("Comece o cadastro de novo.");
        long step = Mfa.verify(secret, nullToEmpty(code).trim(), -1);
        if (step < 0)
            throw new BusinessException(
                    "Código inválido. Confira o horário do celular e digite o código que está aparecendo.");
        users.activateMfa(u.id(), step);
        log.warn("MFA turned on by {}", u.login());
        return new MessageDTO("Autenticador ligado. A partir de agora o login pede o código de 6 dígitos.");
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO disable(CredentialsDTO who, String password, String code) {
        UsersDAO.UserRow u = users.activeById(who.userId().intValue());
        if (u == null || !u.mfa()) throw new BusinessException("O autenticador não está ligado.");
        if (u.master() && Mfa.requiredForMaster())
            throw new ForbiddenException("O autenticador é obrigatório para o usuário master.", "MFA_MANDATORY");
        if (!Passwords.verify(nullToEmpty(password), u.passwordHash())) throw new BusinessException("Senha incorreta.");
        if (!useCode(u.id(), u.mfaSecret(), code, u.mfaStep()))
            throw new BusinessException("Código do autenticador inválido.");
        users.disableMfa(u.id());
        log.warn("MFA turned off by {}", u.login());
        return new MessageDTO("Autenticador desligado.");
    }

    /** the master turns off the authenticator of someone who lost the phone; that person's sessions end */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO disableByMaster(int userId, CredentialsDTO who) {
        String login = users.disableMfa(userId);
        if (login == null) throw new NotFoundException("Usuário não encontrado.");
        sessions.revokeAllOf(login);
        log.warn("MFA of {} turned off by the master {}", login, who.login());
        return new MessageDTO("Autenticador desligado. O usuário entra só com a senha e cadastra o celular de novo.");
    }

    private UsersDAO.UserRow activeUser(CredentialsDTO who) {
        UsersDAO.UserRow u = users.activeById(who.userId().intValue());
        if (u == null) throw new UnauthorizedException("sessão expirada", "SESSION_EXPIRED");
        return u;
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}

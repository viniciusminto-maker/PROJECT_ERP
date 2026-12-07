package com.projecterp.ponto.services.auth;

import com.projecterp.ponto.dao.security.PasswordHistoryDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.TooManyRequestsException;
import com.projecterp.ponto.security.PasswordPolicy;
import com.projecterp.ponto.security.Passwords;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/*
 * The password rules shared by the user's own change, the user management and the MFA screens: the policy (8+ with
 * upper, lower, digit and symbol; not the default one), the history (the last PasswordPolicy.HISTORY cannot come back)
 * and the re-authentication of whoever sets someone else's password (failures count in the login lock).
 */
@Service
@RequiredArgsConstructor
public class PasswordService {
    /** the default password of a new installation can never be chosen */
    private static final Pattern DEFAULT_PASSWORD = Pattern.compile("^admin123\\z", Pattern.CASE_INSENSITIVE);

    /** re-authentication: 5 failures from the same IP + login, 10 of the login from anywhere */
    static final int REAUTH_LIMIT_IP = 5;

    static final int REAUTH_LIMIT_LOGIN = 10;

    private final PasswordHistoryDAO history;
    private final UsersDAO users;
    private final LoginAttemptsService attempts;

    /** a password typed for a user: follows the policy and is not the default one (422 otherwise) */
    public void checkNew(String password) {
        if (PasswordPolicy.problem(password) != null) throw new BusinessException(PasswordPolicy.RULE);
        if (isDefault(password)) throw new BusinessException("Essa senha é a padrão e não pode ser usada.");
    }

    public boolean isDefault(String password) {
        return password != null && DEFAULT_PASSWORD.matcher(password).find();
    }

    /** the new password is the current one or one of the last ones? */
    public boolean reused(int userId, String currentHash, String newPassword) {
        if (currentHash != null && Passwords.verify(newPassword, currentHash)) return true;
        for (String h : history.lastHashes(userId, PasswordPolicy.HISTORY - 1))
            if (Passwords.verify(newPassword, h)) return true;
        return false;
    }

    /** keeps the hash that is leaving (so it does not come back) and only the last ones */
    public void storePrevious(int userId, String previousHash) {
        if (previousHash == null || previousHash.isEmpty()) return;
        history.insert(userId, previousHash);
        history.keepLast(userId, PasswordPolicy.HISTORY - 1);
    }

    /**
     * Re-authentication (review A1): the password of whoever is asking. Wrong = 403 and one more failure in the lock;
     * too many failures = 429.
     */
    public void confirmOwnPassword(String login, String ip, String typed) {
        if (typed == null || typed.isEmpty())
            throw new ForbiddenException(
                    "Confirme com a SUA senha para definir a senha de outro usuário.", "REAUTH_REQUIRED");
        Map<String, Integer> keys = new LinkedHashMap<>();
        keys.put("reauth:" + ip + ":" + login, REAUTH_LIMIT_IP);
        keys.put("reauth:" + login, REAUTH_LIMIT_LOGIN);
        int minutes = attempts.minutesBlocked(keys);
        if (minutes != 0) throw tooManyAttempts(minutes);
        UsersDAO.UserRow me = users.activeByLogin(login);
        if (me == null || !Passwords.verify(typed, me.passwordHash())) {
            attempts.registerFailure(keys.keySet());
            throw new ForbiddenException("Sua senha não confere.", "REAUTH_FAILED");
        }
    }

    static TooManyRequestsException tooManyAttempts(int minutes) {
        return new TooManyRequestsException(
                "Muitas tentativas erradas. Tente de novo em " + minutes + " minuto(s).", "TOO_MANY_ATTEMPTS");
    }
}

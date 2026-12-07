package com.projecterp.ponto.services.auth;

import com.projecterp.ponto.dao.auth.SessionsDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.security.Mfa;
import com.projecterp.ponto.security.PasswordPolicy;
import com.projecterp.ponto.utils.HashUtils;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Sessions of the panel and the integrations, paired devices and the warehouse credential, read and written through
 * SessionsDAO (master). The tokens are random (48 bytes, hex); only their SHA-256 is stored. Used by the authentication
 * filter (security/SessionAuthenticationFilter), by the auth endpoints and by the body-size check of RequestEntryFilter.
 */
@Service
@Slf4j
public class SessionService {
    /** an access token lives one day; the refresh token, 30 days */
    public static final Duration ACCESS_TTL = Duration.ofHours(24);

    public static final Duration REFRESH_TTL = Duration.ofDays(30);

    private static final int TOKEN_BYTES = 48;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SessionsDAO sessions;
    private final UsersDAO users;

    public SessionService(SessionsDAO sessions, UsersDAO users) {
        this.sessions = sessions;
        this.users = users;
    }

    /** a new token pair; expiresIn in milliseconds */
    public record IssuedSession(String token, String refreshToken, long expiresIn) {}

    /**
     * A valid panel session.
     *
     * @param companyIds companies the user may reach; null = every company (master or no restriction)
     */
    public record SessionInfo(
            long sessionId,
            int userId,
            String login,
            String tenant,
            boolean master,
            boolean mfa,
            boolean passwordExpired,
            boolean manageUsers,
            List<Integer> companyIds) {

        /** MFA_MASTER=1 and this master has no authenticator yet */
        public boolean mfaPending() {
            return master && !mfa && Mfa.requiredForMaster();
        }
    }

    /** an active device; companyIds null = every company of the tenant */
    public record DeviceInfo(long id, String name, String tenant, List<Integer> companyIds) {}

    /** a valid warehouse credential; companyIds null = every company */
    public record WarehouseInfo(String login, int userId, List<Integer> companyIds) {}

    public static String hash(String token) {
        return HashUtils.sha256Hex(token);
    }

    public static String newToken() {
        return randomHex(TOKEN_BYTES);
    }

    /** n random bytes in hexadecimal (tokens, credentials, device keys) */
    public static String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    /* ---------------------------------------------------------------- sessions */
    public IssuedSession create(String login, String tenant) {
        String token = newToken();
        String refresh = newToken();
        LocalDateTime now = LocalDateTime.now();
        sessions.insertSession(hash(token), hash(refresh), login, tenant, now.plus(ACCESS_TTL), now.plus(REFRESH_TTL));
        return new IssuedSession(token, refresh, ACCESS_TTL.toMillis());
    }

    /** the session of a token, or null (unknown, revoked, expired or user deactivated) */
    public SessionInfo resolve(String token) {
        if (token == null || token.isEmpty()) return null;
        SessionsDAO.SessionRow s = sessions.sessionByToken(hash(token));
        if (s == null || !s.active() || s.userId() == null) return null;
        if (s.expiresAt() == null || s.expiresAt().isBefore(LocalDateTime.now())) return null;
        touchLater(() -> sessions.touchSession(s.sessionId()));
        List<Integer> companies = s.master() ? null : users.companiesIn(s.userId(), s.tenant());
        return new SessionInfo(
                s.sessionId(),
                s.userId(),
                s.login(),
                s.tenant(),
                s.master(),
                s.mfa(),
                PasswordPolicy.expired(s.passwordChangedAt()),
                s.master() || s.manageUsers(),
                companies == null || companies.isEmpty() ? null : List.copyOf(companies));
    }

    public void revoke(String token) {
        if (token != null && !token.isEmpty()) sessions.revokeByToken(hash(token));
    }

    /** a new pair for a valid refresh token (the old session ends), or null */
    public IssuedSession renew(String refreshToken) {
        SessionsDAO.RefreshRow s = sessions.sessionByRefresh(hash(refreshToken));
        if (s == null || !s.active()) return null;
        if (s.refreshExpiresAt() == null || s.refreshExpiresAt().isBefore(LocalDateTime.now())) return null;
        sessions.revokeById(s.sessionId());
        return create(s.login(), s.tenant());
    }

    /** ends every active session of a login; how many */
    public int revokeAllOf(String login) {
        return sessions.revokeAllOf(login);
    }

    /** ends the other sessions of a login, keeping the one of this token */
    public void revokeOthersOf(String login, String keepToken) {
        sessions.revokeOthersOf(login, hash(keepToken == null ? "" : keepToken));
    }

    /* ---------------------------------------------------------------- devices */
    /** an active device by its token, or null */
    public DeviceInfo device(String token) {
        SessionsDAO.DeviceRow d = sessions.deviceByToken(hash(token));
        if (d == null || !d.active()) return null;
        return new DeviceInfo(
                d.id(), d.name(), d.tenant(), d.companyIds().isEmpty() ? null : List.copyOf(d.companyIds()));
    }

    /** the warehouse credential (X-Almox) of this device and tenant, or null */
    public WarehouseInfo warehouse(String credential, String tenant, long deviceId) {
        SessionsDAO.WarehouseRow w = sessions.warehouseCredential(hash(credential), tenant, deviceId);
        if (w == null) return null;
        List<Integer> companies = w.master() ? null : users.companiesIn(w.userId(), tenant);
        return new WarehouseInfo(
                w.login(), w.userId(), companies == null || companies.isEmpty() ? null : List.copyOf(companies));
    }

    /** last-use date of the device (in the background: it never delays nor fails the request) */
    public void touchDevice(long deviceId) {
        touchLater(() -> sessions.touchDevice(deviceId));
    }

    private static void touchLater(Runnable r) {
        Thread.startVirtualThread(() -> {
            try {
                r.run();
            } catch (RuntimeException e) {
                log.debug("last-use date not saved: {}", e.getClass().getSimpleName());
            }
        });
    }
}

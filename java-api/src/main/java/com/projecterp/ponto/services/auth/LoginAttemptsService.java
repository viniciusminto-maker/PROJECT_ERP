package com.projecterp.ponto.services.auth;

import com.projecterp.ponto.dao.auth.LoginAttemptsDAO;
import com.projecterp.ponto.utils.Constants;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Login lock (was Auth.FAILURES in memory; now login_attempts_api in the master, valid for every API instance).
 * Same rule as before: each failure renews the lock of the key for 15 min; a key is blocked when its failures reached
 * the limit and the lock did not run out. Keys and limits come from the login: "u:<ip>:<login>" 5, "ip:<ip>" 30,
 * "login:<login>" 10 (AuthService). The hourly cleanup is cron/SessionCleanupJob.
 */
@Service
@Slf4j
public class LoginAttemptsService {
    private final LoginAttemptsDAO dao;
    private final Clock clock;

    public LoginAttemptsService(LoginAttemptsDAO dao) {
        this.dao = dao;
        this.clock = Clock.system(Constants.ZONE);
    }

    /** minutes left of the first blocked key, 0 = not blocked; limits per key */
    public int minutesBlocked(Map<String, Integer> limits) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<String, LoginAttemptsDAO.Lock> locks = dao.activeLocks(limits.keySet(), now);
        for (Map.Entry<String, Integer> e : limits.entrySet()) {
            LoginAttemptsDAO.Lock l = locks.get(e.getKey());
            if (l != null && l.failures() >= e.getValue())
                return (int) Math.ceil(Duration.between(now, l.lockedUntil()).toMillis() / 60000.0);
        }
        return 0;
    }

    public void registerFailure(Iterable<String> keys) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        for (String k : keys) dao.registerFailure(k, now, now.plus(Constants.LOGIN_LOCK));
    }

    public void clear(String key) {
        dao.clear(key);
    }

    public int deleteExpired() {
        return dao.deleteExpired(OffsetDateTime.now(clock));
    }
}

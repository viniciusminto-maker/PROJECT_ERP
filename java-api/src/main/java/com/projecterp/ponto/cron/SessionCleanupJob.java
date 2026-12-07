package com.projecterp.ponto.cron;

import com.projecterp.ponto.dao.auth.SessionsDAO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.services.auth.LoginAttemptsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/* Hourly cleanup of the master (was the static ScheduledTasks): expired sessions and expired login locks. */
@Log4j2
@Component
@RequiredArgsConstructor
public class SessionCleanupJob {
    static final long HOUR_MS = 60L * 60 * 1000;
    static final long STARTUP_DELAY_MS = 5_000;

    private final SessionsDAO sessions;
    private final LoginAttemptsService loginAttempts;

    @Scheduled(initialDelay = STARTUP_DELAY_MS, fixedRate = HOUR_MS)
    public void clean() {
        try {
            int n = sessions.deleteExpired();
            if (n > 0) log.info("[cleanup] {} session(s) removed", n);
            int locks = loginAttempts.deleteExpired();
            if (locks > 0) log.info("[cleanup] {} expired login lock(s) removed", locks);
        } catch (RuntimeException e) {
            log.error("[cleanup] {}", ExUtils.formatEx(e));
        }
    }
}

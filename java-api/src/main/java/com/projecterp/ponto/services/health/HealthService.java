package com.projecterp.ponto.services.health;

import com.projecterp.ponto.dao.auth.SessionsDAO;
import com.projecterp.ponto.dtos.auth.HealthDTO;
import com.projecterp.ponto.dtos.auth.VersionDTO;
import com.projecterp.ponto.exceptions.ApiUnavailableException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Public health and version (internet): only says whether the API and the master database are up, never a database or
 * user name. A degraded API still answers 200 so the publication and the link watchdog do not fall; the alert script
 * reads "degraded".
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class HealthService {
    static final String API_VERSION = "1.0.0";

    private final SessionsDAO master;

    public HealthDTO health() {
        try {
            master.ping();
        } catch (RuntimeException e) {
            log.warn(
                    "Health check: master database unavailable ({})",
                    e.getClass().getSimpleName());
            throw new ApiUnavailableException("banco indisponível", "DATABASE_UNAVAILABLE");
        }
        return new HealthDTO("ok", System.currentTimeMillis(), HealthProblems.degraded());
    }

    public VersionDTO version() {
        return new VersionDTO(API_VERSION, System.currentTimeMillis());
    }
}

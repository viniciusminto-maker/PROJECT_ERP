package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_ANONYMOUS;

import com.projecterp.ponto.dtos.auth.HealthDTO;
import com.projecterp.ponto.dtos.auth.VersionDTO;
import com.projecterp.ponto.services.health.HealthService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/* Public health and version (no credential). Contract: docs/contrato/auth.md. */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class HealthController {
    private final HealthService healthService;

    @Operation(summary = "The API and the master database are up (degraded = a startup or tenant problem in the log)")
    @GetMapping("/health")
    @Secured(ROLE_ANONYMOUS)
    public HealthDTO health() {
        return healthService.health();
    }

    @Operation(summary = "API contract version and server time")
    @GetMapping("/version")
    @Secured(ROLE_ANONYMOUS)
    public VersionDTO version() {
        return healthService.version();
    }
}

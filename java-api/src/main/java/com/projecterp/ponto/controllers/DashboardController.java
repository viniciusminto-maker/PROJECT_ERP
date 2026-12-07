package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DASHBOARD_READ;

import com.projecterp.ponto.dtos.dashboard.DashboardDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.dashboard.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/* Management dashboard (read only). Contract old -> new: docs/contrato/dashboard.md. */
@RestController
@RequestMapping("/api/dashboard")
@Log4j2
@RequiredArgsConstructor
public class DashboardController {
    private final DashboardService dashboardService;

    @Operation(summary = "Events, totals per employee/event (estimated value) and the daily series of a period")
    @GetMapping("/data")
    @Secured(ROLE_DASHBOARD_READ)
    public DashboardDTO data(
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return dashboardService.data(startDate, endDate, Credentials.current());
    }
}

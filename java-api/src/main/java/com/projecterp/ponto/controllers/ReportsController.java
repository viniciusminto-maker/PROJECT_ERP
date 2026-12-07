package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_REPORTS_READ;

import com.projecterp.ponto.dtos.reports.ClosureReportDTO;
import com.projecterp.ponto.dtos.reports.HourBankReportDTO;
import com.projecterp.ponto.dtos.reports.OccurrencesReportDTO;
import com.projecterp.ponto.dtos.reports.ReportFiltersDTO;
import com.projecterp.ponto.dtos.reports.ReportRequestDTO;
import com.projecterp.ponto.dtos.reports.TimeCardReportDTO;
import com.projecterp.ponto.dtos.reports.TotalsReportDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.reports.ReportsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Reports: filters, time card, closure, occurrences, totals and hour bank (POST: the filters go in the body). Each report
 * runs in a transaction that ends in rollback. Contract old -> new: docs/contrato/reports.md.
 */
@RestController
@RequestMapping("/api/reports")
@Log4j2
@RequiredArgsConstructor
public class ReportsController {
    private final ReportsService reports;

    @Operation(summary = "Companies, departments, job titles and employees of the report filters")
    @GetMapping("/filters")
    @Secured(ROLE_REPORTS_READ)
    public ReportFiltersDTO filters() {
        return reports.filters(Credentials.current());
    }

    @Operation(summary = "Time card of the employees of the filters (up to 62 days)")
    @PostMapping("/timeCard")
    @Secured(ROLE_REPORTS_READ)
    public TimeCardReportDTO timeCard(@RequestBody @Valid ReportRequestDTO body) {
        return reports.timeCard(body, Credentials.current());
    }

    @Operation(summary = "Closure report of the period that contains the reference date")
    @PostMapping("/closure")
    @Secured(ROLE_REPORTS_READ)
    public List<ClosureReportDTO> closure(@RequestBody @Valid ReportRequestDTO body) {
        return reports.closure(body, Credentials.current());
    }

    @Operation(summary = "Occurrences of the period (up to 400 days)")
    @PostMapping("/occurrences")
    @Secured(ROLE_REPORTS_READ)
    public OccurrencesReportDTO occurrences(@RequestBody @Valid ReportRequestDTO body) {
        return reports.occurrences(body, Credentials.current());
    }

    @Operation(summary = "Totals of the chosen events per employee (up to 400 days)")
    @PostMapping("/totals")
    @Secured(ROLE_REPORTS_READ)
    public TotalsReportDTO totals(@RequestBody @Valid ReportRequestDTO body) {
        return reports.totals(body, Credentials.current());
    }

    @Operation(summary = "Hour bank balances of the period (up to 400 days)")
    @PostMapping("/hourBank")
    @Secured(ROLE_REPORTS_READ)
    public HourBankReportDTO hourBank(@RequestBody @Valid ReportRequestDTO body) {
        return reports.hourBank(body, Credentials.current());
    }
}

package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_TIMESHEET_READ;

import com.projecterp.ponto.dtos.timesheet.CollectiveIssueDTO;
import com.projecterp.ponto.dtos.timesheet.CollectivePendingDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.timesheet.CollectiveTimesheetService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Collective timesheet (read only, although a POST: the filter goes in the body): missing punches, absences, late
 * arrivals and early leaves of many employees. Contract old -> new: docs/contrato/timesheet.md.
 */
@RestController
@RequestMapping("/api/timesheet/collective")
@Log4j2
@RequiredArgsConstructor
public class CollectiveTimesheetController {
    private final CollectiveTimesheetService collectiveService;

    @Operation(summary = "Inconsistencies of the employees of the filter in the period, by name, date and type")
    @PostMapping("/pending")
    @Secured(ROLE_TIMESHEET_READ)
    public List<CollectiveIssueDTO> pending(@RequestBody @Valid CollectivePendingDTO body) {
        return collectiveService.pending(body, Credentials.current());
    }
}

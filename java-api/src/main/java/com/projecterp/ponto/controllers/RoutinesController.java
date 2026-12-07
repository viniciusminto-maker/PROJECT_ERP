package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_ROUTINES_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_ROUTINES_WRITE;

import com.projecterp.ponto.dtos.reports.PayrollExportDTO;
import com.projecterp.ponto.dtos.routines.AfdImportDTO;
import com.projecterp.ponto.dtos.routines.AllowanceScheduleDTO;
import com.projecterp.ponto.dtos.routines.CleanupDTO;
import com.projecterp.ponto.dtos.routines.DailyPointDTO;
import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.dtos.routines.RecalculationDTO;
import com.projecterp.ponto.dtos.routines.RoutineEmployeeDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.reports.PayrollExportService;
import com.projecterp.ponto.services.routines.AfdImportService;
import com.projecterp.ponto.services.routines.AllowanceSchedulesService;
import com.projecterp.ponto.services.routines.CleanupService;
import com.projecterp.ponto.services.routines.DailyPointService;
import com.projecterp.ponto.services.routines.RecalculationService;
import com.projecterp.ponto.services.routines.RoutineJobsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Routines menu: recalculation, AFD import, day cleanup, daily point, allowance schedules and the progress of the
 * routines running in background. Contract old -> new: docs/contrato/routines.md.
 */
@RestController
@RequestMapping("/api/routines")
@Log4j2
@RequiredArgsConstructor
public class RoutinesController {
    private final RoutineJobsService jobs;
    private final RecalculationService recalculation;
    private final AfdImportService afd;
    private final CleanupService cleanup;
    private final DailyPointService daily;
    private final AllowanceSchedulesService allowanceSchedules;
    private final PayrollExportService payroll;

    @Operation(summary = "Progress of a routine running in background")
    @GetMapping("/job/{id}")
    @Secured(ROLE_ROUTINES_READ)
    public JobDTO job(@PathVariable("id") String id) {
        return jobs.find(id, Credentials.current());
    }

    @Operation(summary = "Active employees of the company/calendar")
    @GetMapping("/persons")
    @Secured(ROLE_ROUTINES_READ)
    public List<RoutineEmployeeDTO> persons(
            @RequestParam(name = "companyId", required = false) @Positive(message = "Empresa inválida.")
                    Integer companyId,
            @RequestParam(name = "calendarId", required = false) @Positive(message = "Calendário inválido.")
                    Integer calendarId) {
        return recalculation.employees(companyId, calendarId, Credentials.current());
    }

    @Operation(summary = "Recalculates the employees in background")
    @PostMapping("/recalculate")
    @Secured(ROLE_ROUTINES_WRITE)
    public RecalculationDTO.Result recalculate(@RequestBody @Valid RecalculationDTO.Request body) {
        return recalculation.start(body, Credentials.current());
    }

    @Operation(summary = "Simulates or imports an AFD file")
    @PostMapping("/afd/import")
    @Secured(ROLE_ROUTINES_WRITE)
    public AfdImportDTO.Result importAfd(@RequestBody @Valid AfdImportDTO.Request body) {
        return afd.importAfd(body, Credentials.current());
    }

    @Operation(summary = "Simulates or deletes days (master only)")
    @PostMapping("/cleanup")
    @Secured(ROLE_ROUTINES_WRITE)
    public CleanupDTO.Result cleanup(@RequestBody @Valid CleanupDTO.Request body) {
        return cleanup.clean(body, Credentials.current());
    }

    @Operation(summary = "The day of every employee of a company")
    @GetMapping("/daily")
    @Secured(ROLE_ROUTINES_READ)
    public DailyPointDTO daily(
            @RequestParam(name = "day", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate day,
            @RequestParam(name = "companyId", required = false) Integer companyId) {
        return daily.daily(day, companyId, Credentials.current());
    }

    @Operation(summary = "Allowance schedules and the next free code")
    @GetMapping("/allowanceSchedules")
    @Secured(ROLE_ROUTINES_READ)
    public AllowanceScheduleDTO.ListResult allowanceSchedules() {
        return allowanceSchedules.list();
    }

    @Operation(summary = "An allowance schedule with its dates and employees")
    @GetMapping("/allowanceSchedules/{id:\\d+}")
    @Secured(ROLE_ROUTINES_READ)
    public AllowanceScheduleDTO.Detail allowanceSchedule(@PathVariable("id") int id) {
        return allowanceSchedules.find(id);
    }

    @Operation(summary = "Creates or saves an allowance schedule")
    @PostMapping("/allowanceSchedules")
    @Secured(ROLE_ROUTINES_WRITE)
    public AllowanceScheduleDTO.SaveResult saveAllowanceSchedule(
            @RequestBody @Valid AllowanceScheduleDTO.SaveRequest body) {
        return allowanceSchedules.save(body, Credentials.current());
    }

    @Operation(summary = "Payroll export: preview (JSON) or the CSV/TXT file")
    @PostMapping("/payroll")
    @Secured(ROLE_ROUTINES_READ)
    public ResponseEntity<?> payroll(@RequestBody @Valid PayrollExportDTO.Request body) {
        if (PayrollExportService.isPreview(body))
            return ResponseEntity.ok(payroll.preview(body, Credentials.current()));
        PayrollExportDTO.File f = payroll.file(body, Credentials.current());
        return FileResponses.download(f.contentType(), f.name(), f.content(), null);
    }

    @Operation(summary = "Deletes an allowance schedule")
    @DeleteMapping("/allowanceSchedules/{id:\\d+}")
    @Secured(ROLE_ROUTINES_WRITE)
    public AllowanceScheduleDTO.SaveResult deleteAllowanceSchedule(@PathVariable("id") int id) {
        return allowanceSchedules.delete(id);
    }
}

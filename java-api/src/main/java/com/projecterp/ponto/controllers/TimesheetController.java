package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_TIMESHEET_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_TIMESHEET_WRITE;

import com.projecterp.ponto.dtos.timesheet.AllowanceDTO;
import com.projecterp.ponto.dtos.timesheet.ApproveSuggestionsDTO;
import com.projecterp.ponto.dtos.timesheet.CalculateDTO;
import com.projecterp.ponto.dtos.timesheet.DaysChangeDTO;
import com.projecterp.ponto.dtos.timesheet.GridDTO;
import com.projecterp.ponto.dtos.timesheet.IncludeBatchDTO;
import com.projecterp.ponto.dtos.timesheet.IncludePunchesDTO;
import com.projecterp.ponto.dtos.timesheet.PostingDTO;
import com.projecterp.ponto.dtos.timesheet.PunchActionDTO;
import com.projecterp.ponto.dtos.timesheet.RestoreDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyCreateDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyDeleteDTO;
import com.projecterp.ponto.dtos.timesheet.StandbyPeriodDTO;
import com.projecterp.ponto.dtos.timesheet.SuggestionsDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetEmployeeDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetOptionsDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.timesheet.TimesheetGridViewService;
import com.projecterp.ponto.services.timesheet.TimesheetService;
import com.projecterp.ponto.services.timesheet.TimesheetSuggestionService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Timesheet screen (punch maintenance): employees, grid, including/disregarding/restoring/deleting punches, batch
 * changes, allowance, manual posting, on call, calculate/restore, suggestions and the option lists. Panel users only
 * (a device gets 403). Contract old -> new: docs/contrato/timesheet.md.
 */
@RestController
@RequestMapping("/api/timesheet")
@Log4j2
@RequiredArgsConstructor
public class TimesheetController {
    private final TimesheetService timesheetService;
    private final TimesheetGridViewService gridViewService;
    private final TimesheetSuggestionService suggestionService;

    @Operation(summary = "Employees of the timesheet list (name or badge, company, dismissed ones on request)")
    @GetMapping("/employees")
    @Secured(ROLE_TIMESHEET_READ)
    public List<TimesheetEmployeeDTO> employees(
            @RequestParam(name = "search", defaultValue = "") @Size(max = 100, message = "Busca grande demais.")
                    String search,
            @RequestParam(name = "companyId", required = false) Integer companyId,
            @RequestParam(name = "dismissed", defaultValue = "false") boolean dismissed) {
        return timesheetService.employees(dismissed, companyId, search, Credentials.current());
    }

    @Operation(summary = "The grid of the employee in the period (imports the new punches first)")
    @GetMapping("/grid")
    @Secured(ROLE_TIMESHEET_READ)
    public GridDTO grid(
            @RequestParam(name = "employeeId", required = false) Integer employeeId,
            @RequestParam(name = "start", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate start,
            @RequestParam(name = "end", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(name = "showDisregarded", defaultValue = "false") boolean showDisregarded) {
        return gridViewService.grid(employeeId, start, end, showDisregarded, Credentials.current());
    }

    @Operation(summary = "Includes punches on one day")
    @PostMapping("/punches")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO includePunches(@RequestBody @Valid IncludePunchesDTO body) {
        return timesheetService.includePunches(body, Credentials.current());
    }

    @Operation(summary = "Includes punches on several days with the reason (all or nothing)")
    @PostMapping("/punches/batch")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO includeBatch(@RequestBody @Valid IncludeBatchDTO body) {
        return timesheetService.includeBatch(body, Credentials.current());
    }

    @Operation(summary = "Disregards (O -> D), restores (D -> O) or deletes (included only) a punch")
    @PostMapping("/punches/{id:\\d+}/{action:disregard|restore|delete}")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO changePunch(
            @PathVariable("id") long id,
            @PathVariable("action") String action,
            @RequestBody(required = false) @Valid PunchActionDTO body) {
        return timesheetService.changePunch(
                id, action, body == null ? null : body.justificationId(), Credentials.current());
    }

    @Operation(summary = "Changes the activity, the schedule or the parameter of the dates")
    @PostMapping("/days/{field:activity|schedule|parameter}")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO changeDays(@PathVariable("field") String field, @RequestBody @Valid DaysChangeDTO body) {
        return timesheetService.changeDays(field, body, Credentials.current());
    }

    @Operation(summary = "Allowance (calculo_002) on the dates")
    @PostMapping("/allowance")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO allowance(@RequestBody @Valid AllowanceDTO body) {
        return timesheetService.applyAllowance(body, Credentials.current());
    }

    @Operation(summary = "Manual posting (calculo_011) on the dates")
    @PostMapping("/posting")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO posting(@RequestBody @Valid PostingDTO body) {
        return timesheetService.manualPosting(body, Credentials.current());
    }

    @Operation(summary = "On-call periods of the employee in the period")
    @GetMapping("/onCall")
    @Secured(ROLE_TIMESHEET_READ)
    public List<StandbyPeriodDTO> onCall(
            @RequestParam(name = "employeeId", required = false) Integer employeeId,
            @RequestParam(name = "start", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate start,
            @RequestParam(name = "end", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate end) {
        return timesheetService.standbyList(employeeId, start, end, Credentials.current());
    }

    @Operation(summary = "Adds an on-call period on the dates")
    @PostMapping("/onCall")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO addOnCall(@RequestBody @Valid StandbyCreateDTO body) {
        return timesheetService.addStandby(body, Credentials.current());
    }

    @Operation(summary = "Deletes on-call periods of the employee")
    @PostMapping("/onCall/delete")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO deleteOnCall(@RequestBody @Valid StandbyDeleteDTO body) {
        return timesheetService.deleteStandby(body, Credentials.current());
    }

    @Operation(summary = "Recalculates the period")
    @PostMapping("/calculate")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO calculate(@RequestBody @Valid CalculateDTO body) {
        return timesheetService.calculate(body, Credentials.current());
    }

    @Operation(summary = "Restores the days (included punches, schedule, activity...) and recalculates")
    @PostMapping("/restore")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO restore(@RequestBody @Valid RestoreDTO body) {
        return timesheetService.restore(body, Credentials.current());
    }

    @Operation(summary = "Smart punch suggestions of the period (simulated in the engine and rolled back)")
    @GetMapping("/suggestions")
    @Secured(ROLE_TIMESHEET_READ)
    public SuggestionsDTO suggestions(
            @RequestParam(name = "employeeId", required = false) Integer employeeId,
            @RequestParam(name = "start", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate start,
            @RequestParam(name = "end", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end,
            @RequestParam(name = "simulate", defaultValue = "true") boolean simulate) {
        return suggestionService.suggestions(employeeId, start, end, simulate, Credentials.current());
    }

    @Operation(summary = "Applies the approved suggestions")
    @PostMapping("/suggestions/approve")
    @Secured(ROLE_TIMESHEET_WRITE)
    public TimesheetResultDTO approveSuggestions(@RequestBody @Valid ApproveSuggestionsDTO body) {
        return timesheetService.approveSuggestions(body, Credentials.current());
    }

    @Operation(summary = "Schedules, parameters, events, justifications, punch reasons, activities and engine state")
    @GetMapping("/options")
    @Secured(ROLE_TIMESHEET_READ)
    public TimesheetOptionsDTO options() {
        return timesheetService.options();
    }
}

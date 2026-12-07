package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_CLOSURE_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_CLOSURE_WRITE;

import com.projecterp.ponto.dtos.closure.AutoClosureResultDTO;
import com.projecterp.ponto.dtos.closure.ClosureCloseDTO;
import com.projecterp.ponto.dtos.closure.ClosureCompaniesDTO;
import com.projecterp.ponto.dtos.closure.ClosureHistoryDTO;
import com.projecterp.ponto.dtos.closure.ClosureJobDTO;
import com.projecterp.ponto.dtos.closure.CompanyIdDTO;
import com.projecterp.ponto.dtos.closure.HourBankDTO;
import com.projecterp.ponto.dtos.closure.PeriodChangeDTO;
import com.projecterp.ponto.dtos.closure.PeriodResultDTO;
import com.projecterp.ponto.dtos.closure.UndoSettlementDTO;
import com.projecterp.ponto.dtos.closure.UndoSettlementResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.closure.ClosureJobsService;
import com.projecterp.ponto.services.closure.ClosureService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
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
 * Period closure (Closure screen): situation of the companies, background jobs (close with the publication to sign,
 * automatic summary), change/reopen/go back to the open period, open the previous period, history, hour bank balances
 * and undo the automatic settlement. Contract old -> new: docs/contrato/closure.md.
 */
@RestController
@RequestMapping("/api/closure")
@Log4j2
@RequiredArgsConstructor
public class ClosureController {
    private final ClosureService closureService;
    private final ClosureJobsService jobsService;

    @Operation(summary = "Closure situation of the companies of the caller")
    @GetMapping("/companies")
    @Secured(ROLE_CLOSURE_READ)
    public ClosureCompaniesDTO companies() {
        return jobsService.companies(Credentials.current());
    }

    @Operation(summary = "A background job of the closure (in memory: 404 after a restart)")
    @GetMapping("/job/{id}")
    @Secured(ROLE_CLOSURE_READ)
    public ClosureJobDTO job(@PathVariable("id") String id) {
        return jobsService.job(id, Credentials.current());
    }

    @Operation(summary = "Starts closing the period of a company (background job)")
    @PostMapping("/close")
    @Secured(ROLE_CLOSURE_WRITE)
    public ClosureJobDTO close(@RequestBody @Valid ClosureCloseDTO body) {
        return jobsService.close(body, Credentials.current());
    }

    @Operation(summary = "Sets the open period of a company with free dates")
    @PostMapping("/period")
    @Secured(ROLE_CLOSURE_WRITE)
    public PeriodResultDTO period(@RequestBody @Valid PeriodChangeDTO body) {
        return jobsService.changePeriod(body, Credentials.current());
    }

    @Operation(summary = "Reopens a closed period of the history for consultation")
    @PostMapping("/reopen")
    @Secured(ROLE_CLOSURE_WRITE)
    public PeriodResultDTO reopen(@RequestBody @Valid PeriodChangeDTO body) {
        return jobsService.reopen(body, Credentials.current());
    }

    @Operation(summary = "Goes back to the natural open period without recalculating")
    @PostMapping("/revert")
    @Secured(ROLE_CLOSURE_WRITE)
    public PeriodResultDTO revert(@RequestBody @Valid CompanyIdDTO body) {
        return jobsService.back(body.companyId(), Credentials.current());
    }

    @Operation(summary = "Automatic summary of the open periods at login (at most every 4 hours per tenant)")
    @PostMapping("/auto")
    @Secured(ROLE_CLOSURE_WRITE)
    public AutoClosureResultDTO auto() {
        return jobsService.auto(Credentials.current());
    }

    @Operation(summary = "Reopens the previous period for consultation")
    @PostMapping("/open")
    @Secured(ROLE_CLOSURE_WRITE)
    public PeriodResultDTO open(@RequestBody @Valid CompanyIdDTO body) {
        return closureService.openPrevious(body.companyId(), Credentials.current());
    }

    @Operation(summary = "Closure history of a company")
    @GetMapping("/history")
    @Secured(ROLE_CLOSURE_READ)
    public ClosureHistoryDTO history(
            @RequestParam("companyId") @Positive(message = "Empresa inválida.") int companyId) {
        return closureService.historyOf(companyId, Credentials.current());
    }

    @Operation(summary = "Hour bank balances of a company in a period (default: the open period)")
    @GetMapping("/hourBank")
    @Secured(ROLE_CLOSURE_READ)
    public HourBankDTO hourBank(
            @RequestParam("companyId") @Positive(message = "Empresa inválida.") int companyId,
            @RequestParam(name = "start", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate start,
            @RequestParam(name = "end", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate end) {
        return closureService.hourBank(companyId, start, end, Credentials.current());
    }

    @Operation(summary = "Refused: the settlement is done when closing the period")
    @PostMapping("/settle")
    @Secured(ROLE_CLOSURE_WRITE)
    public void settle() {
        throw new BusinessException(ClosureService.SETTLE_MOVED);
    }

    @Operation(summary = "Undoes (or simulates) the automatic hour bank settlement of a month")
    @PostMapping("/undoSettlement")
    @Secured(ROLE_CLOSURE_WRITE)
    public UndoSettlementResultDTO undoSettlement(@RequestBody @Valid UndoSettlementDTO body) {
        return closureService.undoSettlement(body, Credentials.current());
    }
}

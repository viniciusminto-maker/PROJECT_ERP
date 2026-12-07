package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_TIMESHEET_READ;

import com.projecterp.ponto.dtos.calculation.TimeCalculationDTO;
import com.projecterp.ponto.dtos.calculation.TimeCardPdfDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.calculation.TimeCalculationService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * The app's time calculation (device route, also open to panel users): the periods the app navigates with the grid of
 * the chosen one, and the time card PDF of the same period. Contract old -> new: docs/contrato/time-calculation.md.
 */
@RestController
@RequestMapping("/api/app/timeCalculation")
@Log4j2
@RequiredArgsConstructor
public class TimeCalculationController {
    private final TimeCalculationService timeCalculationService;

    @Operation(summary = "Periods of the employee and the grid, situations and hour bank of the chosen one")
    @GetMapping
    @Secured({ROLE_TIMESHEET_READ, ROLE_DEVICE})
    public TimeCalculationDTO calculation(
            @RequestParam("employeeId") @Positive(message = "Colaborador inválido.") int employeeId,
            @RequestParam(name = "index", defaultValue = "0") @Min(value = 0, message = "Período inválido.")
                    int index) {
        return timeCalculationService.appCalculation(employeeId, index, Credentials.current());
    }

    @Operation(summary = "Time card PDF (base64) of the same period")
    @GetMapping("/pdf")
    @Secured({ROLE_TIMESHEET_READ, ROLE_DEVICE})
    public TimeCardPdfDTO pdf(
            @RequestParam("employeeId") @Positive(message = "Colaborador inválido.") int employeeId,
            @RequestParam(name = "index", defaultValue = "0") @Min(value = 0, message = "Período inválido.")
                    int index) {
        return timeCalculationService.timeCardPdf(employeeId, index, Credentials.current());
    }
}

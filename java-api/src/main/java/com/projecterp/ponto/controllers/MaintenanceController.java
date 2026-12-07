package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_MAINTENANCE_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_MAINTENANCE_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.maintenance.BatchDTO;
import com.projecterp.ponto.dtos.maintenance.BatchSaveDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyResultDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceHistoryDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceHistoryDetailDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceOptionsDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenancePersonDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenancePersonFilterDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.maintenance.MaintenanceService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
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
 * Routines -> General maintenance (as the Saturno): one field of many persons at once, with undo, and saved batches of
 * persons. Contract old -> new: docs/contrato/maintenance.md.
 */
@RestController
@RequestMapping("/api/routines/maintenance")
@Log4j2
@RequiredArgsConstructor
public class MaintenanceController {
    private final MaintenanceService maintenanceService;

    @Operation(summary = "What the maintenance can change and the situation types it launches")
    @GetMapping("/options")
    @Secured(ROLE_MAINTENANCE_READ)
    public MaintenanceOptionsDTO options() {
        return maintenanceService.options();
    }

    @Operation(summary = "Persons of the selection (Saturno filters), at most 5000")
    @GetMapping("/persons")
    @Secured(ROLE_MAINTENANCE_READ)
    public List<MaintenancePersonDTO> persons(
            @RequestParam(name = "companyId", required = false) Integer companyId,
            @RequestParam(name = "departmentId", required = false) Integer departmentId,
            @RequestParam(name = "jobTitleId", required = false) Integer jobTitleId,
            @RequestParam(name = "costCenterId", required = false) Integer costCenterId,
            @RequestParam(name = "scheduleId", required = false) Integer scheduleId,
            @RequestParam(name = "rosterId", required = false) Integer rosterId,
            @RequestParam(name = "parameterId", required = false) Integer parameterId,
            @RequestParam(name = "status", defaultValue = "active")
                    @Pattern(regexp = "active|dismissed|all", message = "Situação inválida.")
                    String status,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 100, message = "Busca grande demais.") String q,
            @RequestParam(name = "batchId", required = false) Integer batchId) {
        return maintenanceService.people(
                new MaintenancePersonFilterDTO(
                        companyId,
                        departmentId,
                        jobTitleId,
                        costCenterId,
                        scheduleId,
                        rosterId,
                        parameterId,
                        status,
                        q,
                        batchId),
                Credentials.current());
    }

    @Operation(summary = "Applies a maintenance to the persons (persons that fail a rule are listed and left out)")
    @PostMapping("/apply")
    @Secured(ROLE_MAINTENANCE_WRITE)
    public MaintenanceApplyResultDTO apply(@RequestBody @Valid MaintenanceApplyDTO body) {
        return maintenanceService.apply(body, Credentials.current());
    }

    @Operation(summary = "The last 200 maintenances")
    @GetMapping("/history")
    @Secured(ROLE_MAINTENANCE_READ)
    public List<MaintenanceHistoryDTO> history() {
        return maintenanceService.history();
    }

    @Operation(summary = "The persons of one maintenance (only the caller's companies)")
    @GetMapping("/history/{sequence:\\d+}")
    @Secured(ROLE_MAINTENANCE_READ)
    public List<MaintenanceHistoryDetailDTO> historyDetail(@PathVariable("sequence") int sequence) {
        return maintenanceService.historyDetail(sequence, Credentials.current());
    }

    @Operation(summary = "Undoes a maintenance (a later one on the same field must be undone first)")
    @PostMapping("/undo/{sequence:\\d+}")
    @Secured(ROLE_MAINTENANCE_WRITE)
    public MessageDTO undo(@PathVariable("sequence") int sequence) {
        return maintenanceService.undo(sequence, Credentials.current());
    }

    @Operation(summary = "Saved batches of persons")
    @GetMapping("/batches")
    @Secured(ROLE_MAINTENANCE_READ)
    public List<BatchDTO> batches() {
        return maintenanceService.batches();
    }

    @Operation(summary = "Saves a batch (the one with the same name is replaced)")
    @PostMapping("/batches")
    @Secured(ROLE_MAINTENANCE_WRITE)
    public SaveResultDTO saveBatch(@RequestBody @Valid BatchSaveDTO body) {
        return maintenanceService.saveBatch(body, Credentials.current());
    }

    @Operation(summary = "Deletes a batch (the persons do not change)")
    @DeleteMapping("/batches/{id:\\d+}")
    @Secured(ROLE_MAINTENANCE_WRITE)
    public MessageDTO deleteBatch(@PathVariable("id") int id) {
        return maintenanceService.deleteBatch(id, Credentials.current());
    }
}

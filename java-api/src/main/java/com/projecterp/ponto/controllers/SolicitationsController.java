package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_SOLICITATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_SOLICITATIONS_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.solicitations.PendingCountDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationApproveDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationCancelDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationCreatedDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationListDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationPhotoDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationRejectDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationRequestDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.solicitations.SolicitationsService;
import com.projecterp.ponto.utils.DateUtils;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Solicitations of the app (forgotten punch, allowance, medical certificate with a photo):
 *   app (device, with the employee credential): POST/GET /api/app/solicitations, POST /api/app/solicitations/{id}/cancel
 *   panel (HR): GET /api/solicitations, GET {id}/photo, POST {id}/reject, POST {id}/approve
 * Contract old -> new: docs/contrato/solicitations.md.
 */
@RestController
@Log4j2
@RequiredArgsConstructor
public class SolicitationsController {
    private final SolicitationsService solicitationsService;

    /* ------------------------------------------------------------------ app (employee, through the Mirror) */

    @Operation(summary = "The employee asks HR (forgotten punch, allowance, medical certificate)")
    @PostMapping("/api/app/solicitations")
    @Secured({ROLE_SOLICITATIONS_WRITE, ROLE_DEVICE})
    public SolicitationCreatedDTO request(@RequestBody @Valid SolicitationRequestDTO body) {
        return solicitationsService.request(body, DateUtils.todayDate(), Credentials.current());
    }

    @Operation(summary = "The employee's requests (pending ones and the last 90 days)")
    @GetMapping("/api/app/solicitations")
    @Secured({ROLE_SOLICITATIONS_READ, ROLE_DEVICE})
    public List<SolicitationDTO> ofEmployee(@RequestParam(name = "employeeId", required = false) Integer employeeId) {
        return solicitationsService.ofEmployee(employeeId, Credentials.current());
    }

    @Operation(summary = "The employee cancels his own pending request")
    @PostMapping("/api/app/solicitations/{id:\\d+}/cancel")
    @Secured({ROLE_SOLICITATIONS_WRITE, ROLE_DEVICE})
    public MessageDTO cancel(
            @PathVariable("id") long id, @RequestBody(required = false) @Valid SolicitationCancelDTO body) {
        return solicitationsService.cancel(id, body == null ? null : body.employeeId(), Credentials.current());
    }

    /* ------------------------------------------------------------------ panel (HR) */

    @Operation(summary = "HR queue: status (PENDING by default, ALL for every one) and name/badge")
    @GetMapping("/api/solicitations")
    @Secured(ROLE_SOLICITATIONS_READ)
    public SolicitationListDTO list(
            @RequestParam(name = "status", required = false) @Size(max = 20, message = "Situação inválida.")
                    String status,
            @RequestParam(name = "search", defaultValue = "") @Size(max = 100, message = "Busca grande demais.")
                    String search) {
        return solicitationsService.list(status, search, Credentials.current());
    }

    @Operation(summary = "Only how many requests are pending (menu badge and home screen)")
    @GetMapping("/api/solicitations/pending-count")
    @Secured(ROLE_SOLICITATIONS_READ)
    public PendingCountDTO pendingCount() {
        return solicitationsService.pendingCount(Credentials.current());
    }

    @Operation(summary = "The photo of a medical certificate")
    @GetMapping("/api/solicitations/{id:\\d+}/photo")
    @Secured(ROLE_SOLICITATIONS_READ)
    public ResponseEntity<byte[]> photo(@PathVariable("id") long id) {
        SolicitationPhotoDTO p = solicitationsService.photo(id, Credentials.current());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .contentType(MediaType.parseMediaType(p.contentType()))
                .body(p.bytes());
    }

    @Operation(summary = "HR rejects a request (the employee sees the reason in the app)")
    @PostMapping("/api/solicitations/{id:\\d+}/reject")
    @Secured(ROLE_SOLICITATIONS_WRITE)
    public MessageDTO reject(
            @PathVariable("id") long id, @RequestBody(required = false) @Valid SolicitationRejectDTO body) {
        return solicitationsService.reject(id, body == null ? null : body.answer(), Credentials.current());
    }

    @Operation(summary = "HR approves a request: applied by the timesheet, in one transaction")
    @PostMapping("/api/solicitations/{id:\\d+}/approve")
    @Secured(ROLE_SOLICITATIONS_WRITE)
    public MessageDTO approve(
            @PathVariable("id") long id, @RequestBody(required = false) @Valid SolicitationApproveDTO body) {
        return solicitationsService.approve(
                id,
                body == null ? new SolicitationApproveDTO(null, null, null, null, null, null, null) : body,
                Credentials.current());
    }
}

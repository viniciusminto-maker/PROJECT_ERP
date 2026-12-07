package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_MASTER;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.tenants.ActivateRequestDTO;
import com.projecterp.ponto.dtos.tenants.ActivationDTO;
import com.projecterp.ponto.dtos.tenants.AttachmentFileDTO;
import com.projecterp.ponto.dtos.tenants.CancelRequestDTO;
import com.projecterp.ponto.dtos.tenants.CancellationDTO;
import com.projecterp.ponto.dtos.tenants.TenantCompanyDTO;
import com.projecterp.ponto.dtos.tenants.TenantCountsDTO;
import com.projecterp.ponto.dtos.tenants.TenantCreateDTO;
import com.projecterp.ponto.dtos.tenants.TenantJobDTO;
import com.projecterp.ponto.dtos.tenants.TenantsPageDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.tenants.TenantCreationService;
import com.projecterp.ponto.services.tenants.TenantsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Client tenants (master only; only on the admin port, AdminPort): list, monitor, companies, cancellation, activation
 * with documentation and the creation of a new tenant (background job). Contract old -> new: docs/contrato/tenants.md.
 */
@RestController
@RequestMapping("/api/admin/tenants")
@Log4j2
@RequiredArgsConstructor
public class TenantsController {
    private final TenantsService tenantsService;
    private final TenantCreationService creationService;

    @Operation(summary = "Configured tenants and the template tenant")
    @GetMapping
    @Secured(ROLE_MASTER)
    public TenantsPageDTO list() {
        return tenantsService.list();
    }

    @Operation(summary = "Monitor: employees, companies, users, devices and the last punch of each tenant")
    @GetMapping("/count")
    @Secured(ROLE_MASTER)
    public TenantCountsDTO counts() {
        return tenantsService.counts();
    }

    @Operation(summary = "Cancellations in force")
    @GetMapping("/cancellations")
    @Secured(ROLE_MASTER)
    public List<CancellationDTO> cancellations() {
        return tenantsService.cancellations();
    }

    @Operation(summary = "Cancels a tenant now or on a future date (only takes it off the air)")
    @PostMapping("/{id}/cancel")
    @Secured(ROLE_MASTER)
    public MessageDTO cancel(@PathVariable("id") String id, @RequestBody @Valid CancelRequestDTO body) {
        return tenantsService.cancel(id, body, Credentials.current());
    }

    @Operation(summary = "Puts a cancelled tenant on the air again, with the reason and the documentation")
    @PostMapping("/{id}/activate")
    @Secured(ROLE_MASTER)
    public MessageDTO activate(@PathVariable("id") String id, @RequestBody @Valid ActivateRequestDTO body) {
        return tenantsService.activate(id, body, Credentials.current());
    }

    @Operation(summary = "Recorded activations (last 200)")
    @GetMapping("/activations")
    @Secured(ROLE_MASTER)
    public List<ActivationDTO> activations() {
        return tenantsService.activations();
    }

    @Operation(summary = "Downloads the attachment of an activation")
    @GetMapping("/activations/{id:\\d+}/attachment")
    @Secured(ROLE_MASTER)
    public ResponseEntity<byte[]> attachment(@PathVariable("id") long id) {
        AttachmentFileDTO file = tenantsService.attachment(id);
        return FileResponses.download(file.type(), file.name(), file.content(), "private, no-store");
    }

    @Operation(summary = "Progress of a tenant creation")
    @GetMapping("/jobs/{id}")
    @Secured(ROLE_MASTER)
    public TenantJobDTO job(@PathVariable("id") String id) {
        return creationService.job(id);
    }

    @Operation(summary = "Companies of a tenant")
    @GetMapping("/{id}/companies")
    @Secured(ROLE_MASTER)
    public List<TenantCompanyDTO> companies(@PathVariable("id") String id) {
        return tenantsService.companies(id);
    }

    @Operation(summary = "Starts the creation of a new tenant (structure by migrations, configuration, sample data)")
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Secured(ROLE_MASTER)
    public TenantJobDTO create(@RequestBody @Valid TenantCreateDTO body) {
        return creationService.start(body, Credentials.current());
    }
}

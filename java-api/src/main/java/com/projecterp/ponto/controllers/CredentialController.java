package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;

import com.projecterp.ponto.dtos.credential.CredentialDTO;
import com.projecterp.ponto.dtos.credential.CredentialRequestDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.credential.CredentialService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Employee credential (review N2): the paired device (not the warehouse credential) asks it right after recognizing a
 * face; the app sends it in X-Colaborador on the routes of one employee. Contract: docs/contrato/credential.md.
 */
@RestController
@RequestMapping("/api/app/credential")
@Log4j2
@RequiredArgsConstructor
public class CredentialController {
    private final CredentialService credentialService;

    @Operation(summary = "A 10-minute credential of the employee whose face the server checked now")
    @PostMapping
    @Secured(ROLE_DEVICE)
    public CredentialDTO issue(@RequestBody @Valid CredentialRequestDTO body) {
        return credentialService.issueFor(Credentials.current(), body);
    }
}

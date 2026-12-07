package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;

import com.projecterp.ponto.dtos.documents.AppDocumentDTO;
import com.projecterp.ponto.dtos.documents.AppDocumentsDTO;
import com.projecterp.ponto.dtos.documents.SignRequestDTO;
import com.projecterp.ponto.dtos.documents.SignResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.documents.AppDocumentsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Documents in the time clock app (Authorization: Device + the employee credential X-Colaborador of the person): the
 * employee's documents, opening one and signing it with a photo checked against the face registration. Only devices
 * (SecurityConfiguration.DEVICE_ROUTES). Contract: docs/contrato/documents.md.
 */
@RestController
@RequestMapping("/api/app/documents")
@Log4j2
@RequiredArgsConstructor
public class AppDocumentsController {
    private final AppDocumentsService appDocumentsService;

    @Operation(summary = "The employee's documents (pending first) and how many are pending")
    @GetMapping
    @Secured(ROLE_DEVICE)
    public AppDocumentsDTO list(@RequestParam("personId") @Positive(message = "Colaborador inválido.") int personId) {
        return appDocumentsService.list(personId, Credentials.current());
    }

    @Operation(summary = "Opens a document of the employee (marks it as seen)")
    @GetMapping("/{signatureId:\\d+}")
    @Secured(ROLE_DEVICE)
    public AppDocumentDTO getById(
            @PathVariable("signatureId") int signatureId,
            @RequestParam("personId") @Positive(message = "Colaborador inválido.") int personId) {
        return appDocumentsService.document(signatureId, personId, Credentials.current());
    }

    @Operation(summary = "Signs a document with the drawn signature and a photo checked against the face registration")
    @PostMapping("/{signatureId:\\d+}/sign")
    @Secured(ROLE_DEVICE)
    public SignResultDTO sign(@PathVariable("signatureId") int signatureId, @RequestBody @Valid SignRequestDTO body) {
        return appDocumentsService.sign(signatureId, body, Credentials.current());
    }
}

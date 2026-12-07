package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_MASTER;

import com.projecterp.ponto.dtos.imports.ImportDefaultsDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO;
import com.projecterp.ponto.dtos.imports.SaturnoDatabaseDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.imports.ImportService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.util.List;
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
 * Saturno import (SQL Server), master only and only on the admin port (/api/admin/*). The Saturno is read in Java
 * (mssql-jdbc). Contract old -> new: docs/contrato/import.md.
 */
@RestController
@RequestMapping("/api/admin/import")
@Log4j2
@RequiredArgsConstructor
public class ImportController {
    private final ImportService importService;

    @Operation(summary = "Databases of the SQL Server that have the Saturno tables")
    @GetMapping("/sources")
    @Secured(ROLE_MASTER)
    public List<SaturnoDatabaseDTO> sources(
            @RequestParam(name = "server", defaultValue = "")
                    @Pattern(
                            regexp = "^\\s*([A-Za-z0-9_.\\-\\\\,]{1,120})?\\s*$",
                            message = "Nome de servidor inválido.")
                    String server) {
        return importService.sources(server.trim());
    }

    @Operation(summary = "Parameters and schedules of the target tenant")
    @GetMapping("/{tenant}/defaults")
    @Secured(ROLE_MASTER)
    public ImportDefaultsDTO defaults(@PathVariable("tenant") String tenant) {
        return importService.defaults(tenant);
    }

    @Operation(
            summary = "Imports companies, departments, cost centers, jobs, schedules and employees (simulate = undo)")
    @PostMapping("/registration")
    @Secured(ROLE_MASTER)
    public RegistrationImportResultDTO registration(@RequestBody @Valid RegistrationImportDTO body) {
        return importService.importRegistration(body, Credentials.current());
    }
}

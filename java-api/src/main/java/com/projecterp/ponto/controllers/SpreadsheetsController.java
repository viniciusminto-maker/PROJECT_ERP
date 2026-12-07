package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_SPREADSHEETS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_SPREADSHEETS_WRITE;

import com.projecterp.ponto.dtos.spreadsheets.SpreadsheetDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.spreadsheets.SpreadsheetsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Settings -> Spreadsheets: the registrations, the template and the export (.xlsx) and the import (check or save).
 * Contract old -> new: docs/contrato/spreadsheets.md. The role of each registration is checked in the service.
 */
@RestController
@RequestMapping("/api/spreadsheets")
@Log4j2
@RequiredArgsConstructor
public class SpreadsheetsController {
    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final SpreadsheetsService spreadsheetsService;

    @Operation(summary = "The registrations that have a spreadsheet, with their columns")
    @GetMapping
    @Secured(ROLE_SPREADSHEETS_READ)
    public List<SpreadsheetDTO.Item> list() {
        return spreadsheetsService.list(Credentials.current());
    }

    @Operation(summary = "The template (empty, with instructions) or the export of a registration, as .xlsx")
    @GetMapping("/{key}/{type:template|export}")
    @Secured(ROLE_SPREADSHEETS_READ)
    public ResponseEntity<byte[]> file(@PathVariable("key") String key, @PathVariable("type") String type) {
        SpreadsheetDTO.File f = spreadsheetsService.file(key, "template".equals(type), Credentials.current());
        return FileResponses.download(XLSX.toString(), f.fileName(), f.content(), "private, no-store");
    }

    @Operation(summary = "Imports a spreadsheet (.xlsx or .csv in base64); checkOnly=true only shows what it would do")
    @PostMapping("/{key}/import")
    @Secured(ROLE_SPREADSHEETS_WRITE)
    public SpreadsheetDTO.ImportResult importFile(
            @PathVariable("key") String key, @RequestBody @Valid SpreadsheetDTO.ImportRequest body) {
        return spreadsheetsService.importFile(key, body, Credentials.current());
    }
}

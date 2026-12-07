package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_LOG_READ;

import com.projecterp.ponto.dtos.log.ChangeLogQueryDTO;
import com.projecterp.ponto.dtos.log.LogDTO;
import com.projecterp.ponto.dtos.log.SystemLogQueryDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.log.ChangeLogService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Settings -> change log (log_api) and system log (hs_tb_01981): the pages of the screens and the CSV exports.
 * Contract old -> new: docs/contrato/log.md. A user restricted to some companies is refused (checked in the service).
 */
@RestController
@RequestMapping("/api/log")
@Log4j2
@RequiredArgsConstructor
public class LogController {
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final ChangeLogService changeLogService;

    @Operation(summary = "A page (100 rows) of the change log of the tenant")
    @GetMapping
    @Secured(ROLE_LOG_READ)
    public LogDTO.ChangePage changes(@Valid @ModelAttribute ChangeLogQueryDTO query) {
        return changeLogService.changes(query.filter(), query.pageOrFirst(), Credentials.current());
    }

    @Operation(summary = "The change log as CSV (up to 50,000 rows, same filters)")
    @GetMapping("/csv")
    @Secured(ROLE_LOG_READ)
    public ResponseEntity<byte[]> changesCsv(@Valid @ModelAttribute ChangeLogQueryDTO query) {
        return csv(changeLogService.changesCsv(query.filter(), Credentials.current()));
    }

    @Operation(summary = "A page (100 rows) of the system operations log, searchable by every column")
    @GetMapping("/system")
    @Secured(ROLE_LOG_READ)
    public LogDTO.SystemPage system(@Valid @ModelAttribute SystemLogQueryDTO query) {
        return changeLogService.system(query.filter(), query.pageOrFirst(), Credentials.current());
    }

    @Operation(summary = "The system log as CSV (up to 50,000 rows, same filters)")
    @GetMapping("/system/csv")
    @Secured(ROLE_LOG_READ)
    public ResponseEntity<byte[]> systemCsv(@Valid @ModelAttribute SystemLogQueryDTO query) {
        return csv(changeLogService.systemCsv(query.filter(), Credentials.current()));
    }

    private static ResponseEntity<byte[]> csv(LogDTO.CsvFile file) {
        return FileResponses.download(CSV.toString(), file.fileName(), file.content(), null);
    }
}

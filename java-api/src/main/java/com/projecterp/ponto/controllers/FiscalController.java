package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_FISCAL_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_FISCAL_WRITE;

import com.projecterp.ponto.dtos.fiscal.AejRequestDTO;
import com.projecterp.ponto.dtos.fiscal.AfdRequestDTO;
import com.projecterp.ponto.dtos.fiscal.CertificateDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalConfigDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalConfigSaveDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalFileDTO;
import com.projecterp.ponto.dtos.fiscal.RepsDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.fiscal.FiscalService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Fiscal files of the Portaria MTP 671/2021 (Settings -> AFD/AEJ): REPs, signing certificate, REP-P configuration, AEJ
 * and AFD. Contract old -> new: docs/contrato/fiscal.md.
 */
@RestController
@RequestMapping("/api/fiscal")
@Log4j2
@RequiredArgsConstructor
public class FiscalController {
    private final FiscalService fiscalService;

    @Operation(summary = "REP-P of each establishment and the physical clocks with punches")
    @GetMapping("/reps")
    @Secured(ROLE_FISCAL_READ)
    public RepsDTO reps() {
        return fiscalService.reps();
    }

    @Operation(summary = "The ICP-Brasil certificate that signs the files")
    @GetMapping("/certificate")
    @Secured(ROLE_FISCAL_READ)
    public CertificateDTO certificate() {
        return fiscalService.certificate();
    }

    @Operation(summary = "REP-P configuration of the tenant")
    @GetMapping("/config")
    @Secured(ROLE_FISCAL_READ)
    public FiscalConfigDTO config() {
        return fiscalService.config();
    }

    @Operation(summary = "Saves the REP-P configuration (administrator without company restriction)")
    @PostMapping("/config")
    @Secured(ROLE_FISCAL_WRITE)
    public FiscalConfigDTO saveConfig(@RequestBody @Valid FiscalConfigSaveDTO body) {
        return fiscalService.saveConfig(body, Credentials.current());
    }

    @Operation(summary = "AEJ of a company in a period (signed .p7s when a certificate is configured)")
    @PostMapping("/aej")
    @Secured(ROLE_FISCAL_READ)
    public FiscalFileDTO aej(@RequestBody @Valid AejRequestDTO body) {
        return fiscalService.aej(body, Credentials.current());
    }

    @Operation(summary = "AFD of a REP-P establishment (whole ARP) or of a physical clock in a period")
    @PostMapping("/afd")
    @Secured(ROLE_FISCAL_READ)
    public FiscalFileDTO afd(@RequestBody @Valid AfdRequestDTO body) {
        return fiscalService.afd(body, Credentials.current());
    }
}

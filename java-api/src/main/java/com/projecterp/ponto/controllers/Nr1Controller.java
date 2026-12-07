package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_NR1_MANAGE;
import static com.projecterp.ponto.utils.Roles.ROLE_NR1_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_NR1_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ActivationDTO;
import com.projecterp.ponto.dtos.nr1.Nr1CompaniesDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyChangeDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyTenantDTO;
import com.projecterp.ponto.dtos.nr1.Nr1MonitorDTO;
import com.projecterp.ponto.dtos.nr1.Nr1PersonHistoryDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsInputDTO;
import com.projecterp.ponto.dtos.nr1.Nr1ReadingsResultDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TermDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.nr1.Nr1KeyService;
import com.projecterp.ponto.services.nr1.Nr1PanelService;
import com.projecterp.ponto.services.nr1.Nr1ReadingService;
import com.projecterp.ponto.services.nr1.Nr1SettingsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * NR-1 (psychosocial risk support indicator from the face at punch time): the key per company (off by default), the
 * readings sent by the app, the team monitor and the history of one employee (sensitive data: master only, checked and
 * logged in the service), and Settings -> NR-1 of every tenant (master only). Contract old -> new: docs/contrato/nr1.md.
 */
@RestController
@RequestMapping("/api/nr1")
@Log4j2
@RequiredArgsConstructor
public class Nr1Controller {
    private static final String DATE = "^\\d{4}-\\d{2}-\\d{2}$";
    private static final String DATES_MESSAGE = "Informe a data inicial e a final.";

    private final Nr1SettingsService settingsService;
    private final Nr1KeyService keyService;
    private final Nr1ReadingService readingService;
    private final Nr1PanelService panelService;

    @Operation(summary = "Companies of the tenant with their NR-1 key")
    @GetMapping("/companies")
    @Secured(ROLE_NR1_READ)
    public Nr1CompaniesDTO companies() {
        return settingsService.companies(Credentials.current());
    }

    @Operation(summary = "Switches the NR-1 of a company on or off (master; legal basis, responsible person, term)")
    @PutMapping("/companies/{id:\\d+}")
    @Secured(ROLE_NR1_WRITE)
    public MessageDTO saveCompany(@PathVariable("id") int id, @RequestBody @Valid Nr1ActivationDTO body) {
        return settingsService.saveCompany(id, body, Credentials.current());
    }

    @Operation(summary = "Stores NR-1 readings sent by the app (numbers only; companies with the NR-1 on)")
    @PostMapping("/reading")
    @Secured(ROLE_NR1_WRITE)
    public Nr1ReadingsResultDTO reading(@RequestBody @Valid Nr1ReadingsInputDTO body) {
        return readingService.save(body);
    }

    @Operation(summary = "Team monitor by day (sensitive: master only, every query is logged)")
    @GetMapping("/data")
    @Secured(ROLE_NR1_READ)
    public Nr1MonitorDTO data(
            @RequestParam(name = "from", required = false)
                    @NotNull(message = DATES_MESSAGE)
                    @Pattern(regexp = DATE, message = DATES_MESSAGE)
                    String from,
            @RequestParam(name = "to", required = false)
                    @NotNull(message = DATES_MESSAGE)
                    @Pattern(regexp = DATE, message = DATES_MESSAGE)
                    String to,
            @RequestParam(name = "window", required = false) @Size(max = 10, message = "Janela inválida.")
                    String window,
            @RequestParam(name = "hours", required = false) Integer hours,
            @RequestParam(name = "companyId", required = false) Integer companyId,
            @RequestParam(name = "departmentId", required = false) Integer departmentId,
            @RequestParam(name = "jobTitleId", required = false) Integer jobTitleId,
            @RequestParam(name = "personId", required = false) Integer personId) {
        return panelService.monitor(
                from, to, window, hours, companyId, departmentId, jobTitleId, personId, Credentials.current());
    }

    @Operation(summary = "NR-1 history of one employee (sensitive: master only, every query is logged)")
    @GetMapping("/person")
    @Secured(ROLE_NR1_READ)
    public Nr1PersonHistoryDTO person(
            @RequestParam(name = "personId", required = false)
                    @NotNull(message = "Informe o colaborador.")
                    @Positive(message = "Informe o colaborador.")
                    Integer personId,
            @RequestParam(name = "from", required = false) @Size(max = 10, message = "Data inválida.") String from,
            @RequestParam(name = "to", required = false) @Size(max = 10, message = "Data inválida.") String to,
            @RequestParam(name = "window", required = false) @Size(max = 10, message = "Janela inválida.")
                    String window,
            @RequestParam(name = "hours", required = false) Integer hours) {
        return panelService.person(personId, from, to, window, hours, Credentials.current());
    }

    @Operation(summary = "The acknowledgement term accepted when switching the NR-1 on (master)")
    @GetMapping("/term")
    @Secured(ROLE_NR1_MANAGE)
    public Nr1TermDTO term() {
        return settingsService.term();
    }

    @Operation(summary = "NR-1 key of every tenant and its companies, with counters (master)")
    @GetMapping("/keys")
    @Secured(ROLE_NR1_MANAGE)
    public List<Nr1KeyTenantDTO> keys() {
        return keyService.tenants(Credentials.current());
    }

    @Operation(summary = "Switches one company (id) or every company (all) of a tenant (master)")
    @PutMapping("/keys/{tenant}/{company:\\d+|all}")
    @Secured(ROLE_NR1_MANAGE)
    public Nr1KeyChangeDTO saveKey(
            @PathVariable("tenant") @Size(max = 64, message = "Base inválida.") String tenant,
            @PathVariable("company") String company,
            @RequestBody @Valid Nr1ActivationDTO body) {
        return keyService.save(tenant, company, body, Credentials.current());
    }
}

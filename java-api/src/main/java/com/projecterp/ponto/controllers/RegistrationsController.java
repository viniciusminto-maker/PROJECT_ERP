package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_WRITE;

import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.registrations.CompanyDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveResultDTO;
import com.projecterp.ponto.dtos.registrations.EventDTO;
import com.projecterp.ponto.dtos.registrations.FileDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableSummaryDTO;
import com.projecterp.ponto.dtos.registrations.ParameterDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.ParameterSummaryDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSaveDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.registrations.CompaniesService;
import com.projecterp.ponto.services.registrations.OvertimeTablesService;
import com.projecterp.ponto.services.registrations.ParametersService;
import com.projecterp.ponto.services.registrations.RegistrationLookupsService;
import com.projecterp.ponto.services.registrations.SchedulesService;
import com.projecterp.ponto.services.registrations.SimpleParameterService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Registrations: companies (+ logo), schedules, overtime tables and calculation parameters (+ the wizard), with the
 * lookups of their screens (events, cities, who uses a registration). Contract old -> new: docs/contrato/registrations.md.
 * Every panel user reaches these routes (as before); a user restricted to some companies only reaches those companies
 * and cannot create one (checked in the service). Devices do not reach them.
 */
@RestController
@RequestMapping("/api/registrations")
@Log4j2
@RequiredArgsConstructor
public class RegistrationsController {
    private final RegistrationLookupsService lookupsService;
    private final CompaniesService companiesService;
    private final SchedulesService schedulesService;
    private final OvertimeTablesService overtimeTablesService;
    private final ParametersService parametersService;
    private final SimpleParameterService simpleParameterService;

    private static ResponseEntity<byte[]> file(FileDTO f, boolean attachment) {
        return attachment
                ? FileResponses.download(f.contentType(), f.fileName(), f.content(), null)
                : FileResponses.headers(f.contentType(), null, null, "no-cache").body(f.content());
    }

    /* ---------------- lookups ---------------- */

    @Operation(summary = "Active events for the event fields")
    @GetMapping("/events")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<EventDTO> events() {
        return lookupsService.events();
    }

    @Operation(summary = "Up to 50 cities of the state whose name starts with q")
    @GetMapping("/cities")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<CityDTO> cities(
            @RequestParam(name = "state", defaultValue = "") @Size(max = 10, message = "UF inválida.") String state,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 100, message = "Busca grande demais.") String q) {
        return lookupsService.cities(state, q);
    }

    @Operation(summary = "CSV of the active employees that use a company, schedule, roster or parameter")
    @GetMapping("/usedBy/{type:company|schedule|roster|parameter}/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public ResponseEntity<byte[]> usedBy(@PathVariable("type") String type, @PathVariable("id") int id) {
        return file(lookupsService.usedBy(type, id, Credentials.current()), true);
    }

    /* ---------------- companies ---------------- */

    @Operation(summary = "Companies of the caller with their active employees")
    @GetMapping("/companies")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<CompanyDTO> companies() {
        return companiesService.list(Credentials.current());
    }

    @Operation(summary = "A company")
    @GetMapping("/companies/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public CompanyDTO company(@PathVariable("id") int id) {
        return companiesService.getById(id, Credentials.current());
    }

    @Operation(summary = "The logo of a company (PNG or JPEG)")
    @GetMapping("/companies/{id:\\d+}/logo")
    @Secured(ROLE_REGISTRATIONS_READ)
    public ResponseEntity<byte[]> companyLogo(@PathVariable("id") int id) {
        return file(companiesService.logo(id, Credentials.current()), false);
    }

    @Operation(summary = "Creates a company")
    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public CompanySaveResultDTO createCompany(@RequestBody @Valid CompanySaveDTO body) {
        return companiesService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves a company")
    @PutMapping("/companies/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public CompanySaveResultDTO updateCompany(@PathVariable("id") int id, @RequestBody @Valid CompanySaveDTO body) {
        return companiesService.update(id, body, Credentials.current());
    }

    @Operation(summary = "Deletes a company without active employees")
    @DeleteMapping("/companies/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public MessageDTO deleteCompany(@PathVariable("id") int id) {
        return companiesService.delete(id, Credentials.current());
    }

    /* ---------------- schedules ---------------- */

    @Operation(summary = "Schedules with their active employees and a summary of the week")
    @GetMapping("/schedules")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<ScheduleSummaryDTO> schedules() {
        return schedulesService.list();
    }

    @Operation(summary = "A schedule with its 7 days")
    @GetMapping("/schedules/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public ScheduleDTO schedule(@PathVariable("id") int id) {
        return schedulesService.getById(id);
    }

    @Operation(summary = "Creates a schedule")
    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO createSchedule(@RequestBody @Valid ScheduleSaveDTO body) {
        return schedulesService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves a schedule")
    @PutMapping("/schedules/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO updateSchedule(@PathVariable("id") int id, @RequestBody @Valid ScheduleSaveDTO body) {
        return schedulesService.update(id, body);
    }

    @Operation(summary = "Deletes a schedule no active employee uses")
    @DeleteMapping("/schedules/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public MessageDTO deleteSchedule(@PathVariable("id") int id) {
        return schedulesService.delete(id);
    }

    /* ---------------- overtime tables ---------------- */

    @Operation(summary = "Overtime tables")
    @GetMapping("/overtimeTables")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<OvertimeTableSummaryDTO> overtimeTables() {
        return overtimeTablesService.list();
    }

    @Operation(summary = "An overtime table with its week")
    @GetMapping("/overtimeTables/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public OvertimeTableDTO overtimeTable(@PathVariable("id") int id) {
        return overtimeTablesService.getById(id);
    }

    /* ---------------- parameters ---------------- */

    @Operation(summary = "Calculation parameters with their active employees")
    @GetMapping("/parameters")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<ParameterSummaryDTO> parameters() {
        return parametersService.list();
    }

    @Operation(summary = "A calculation parameter with its overtime tables and hour bank")
    @GetMapping("/parameters/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public ParameterDTO parameter(@PathVariable("id") int id) {
        return parametersService.getById(id);
    }

    @Operation(summary = "Creates a calculation parameter")
    @PostMapping("/parameters")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO createParameter(@RequestBody @Valid ParameterSaveDTO body) {
        return parametersService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves a calculation parameter")
    @PutMapping("/parameters/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO updateParameter(@PathVariable("id") int id, @RequestBody @Valid ParameterSaveDTO body) {
        return parametersService.update(id, body);
    }

    @Operation(summary = "Deletes a calculation parameter no active employee uses")
    @DeleteMapping("/parameters/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public MessageDTO deleteParameter(@PathVariable("id") int id) {
        return parametersService.delete(id);
    }

    @Operation(summary = "The wizard view of a parameter (mode read from the day overtime table)")
    @GetMapping("/parameters/{id:\\d+}/simple")
    @Secured(ROLE_REGISTRATIONS_READ)
    public SimpleParameterDTO simpleParameter(@PathVariable("id") int id) {
        return simpleParameterService.get(id);
    }

    @Operation(summary = "Saves a parameter by the wizard")
    @PutMapping("/parameters/{id:\\d+}/simple")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SimpleParameterSaveResultDTO saveSimpleParameter(
            @PathVariable("id") int id, @RequestBody @Valid SimpleParameterSaveDTO body) {
        return simpleParameterService.save(body, id, Credentials.current());
    }

    @Operation(summary = "Creates a parameter by the wizard from an existing one of the same mode")
    @PostMapping("/parameters/simple")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SimpleParameterSaveResultDTO createSimpleParameter(@RequestBody @Valid SimpleParameterSaveDTO body) {
        return simpleParameterService.save(body, 0, Credentials.current());
    }
}

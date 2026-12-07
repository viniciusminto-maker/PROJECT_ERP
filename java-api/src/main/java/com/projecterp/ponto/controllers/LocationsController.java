package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_LOCATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;

import com.projecterp.ponto.dtos.locations.CsvFileDTO;
import com.projecterp.ponto.dtos.locations.FenceSaveDTO;
import com.projecterp.ponto.dtos.locations.FencesResultDTO;
import com.projecterp.ponto.dtos.locations.LocationEmployeesDTO;
import com.projecterp.ponto.dtos.locations.LocationFiltersDTO;
import com.projecterp.ponto.dtos.locations.LocationPersonReportDTO;
import com.projecterp.ponto.dtos.locations.PersonGeofenceDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.locations.LocationsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Locations: virtual fences in the person registration and the report of where each employee punched (GPS of the app)
 * and signed documents, with the spreadsheet of the punches outside the fence. Contract old -> new:
 * docs/contrato/locations.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class LocationsController {
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LocationsService locationsService;

    @Operation(summary = "Virtual fences of an employee and the last known position")
    @GetMapping("/persons/{personId:\\d+}/geofence")
    @Secured(ROLE_PERSONS_READ)
    public PersonGeofenceDTO geofence(@PathVariable("personId") int personId) {
        return locationsService.geofence(personId, Credentials.current());
    }

    @Operation(summary = "Creates (no id) or saves (id) a virtual fence")
    @PostMapping("/persons/{personId:\\d+}/geofence")
    @Secured(ROLE_PERSONS_WRITE)
    public FencesResultDTO saveFence(@PathVariable("personId") int personId, @RequestBody @Valid FenceSaveDTO body) {
        return locationsService.saveFence(personId, body, Credentials.current());
    }

    @Operation(summary = "Deactivates one fence (id) or every fence of the employee")
    @DeleteMapping("/persons/{personId:\\d+}/geofence")
    @Secured(ROLE_PERSONS_WRITE)
    public FencesResultDTO deactivateFences(
            @PathVariable("personId") int personId, @RequestParam(name = "id", required = false) Integer id) {
        return locationsService.deactivateFences(personId, id, Credentials.current());
    }

    @Operation(summary = "Filters of the locations report (companies of the caller, departments)")
    @GetMapping("/locations/filters")
    @Secured(ROLE_LOCATIONS_READ)
    public LocationFiltersDTO filters() {
        return locationsService.filters(Credentials.current());
    }

    @Operation(summary = "Employees with punches in the period, the ones outside the fence first")
    @GetMapping("/locations/employees")
    @Secured(ROLE_LOCATIONS_READ)
    public LocationEmployeesDTO employees(
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "until", required = false) String until,
            @RequestParam(name = "q", required = false) @Size(max = 100, message = "Busca grande demais.") String q,
            @RequestParam(name = "companyId", required = false) Integer companyId,
            @RequestParam(name = "departmentId", required = false) Integer departmentId,
            @RequestParam(name = "outside", defaultValue = "false") boolean outside) {
        return locationsService.employees(
                new LocationsService.EmployeeQuery(from, until, q, companyId, departmentId, outside),
                Credentials.current());
    }

    @Operation(summary = "Punches and signatures of an employee in the period, evaluated against the fences")
    @GetMapping("/locations/person/{personId:\\d+}")
    @Secured(ROLE_LOCATIONS_READ)
    public LocationPersonReportDTO person(
            @PathVariable("personId") int personId,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "until", required = false) String until) {
        return locationsService.personReport(personId, from, until, Credentials.current());
    }

    @Operation(summary = "Spreadsheet (CSV) of the punches outside the virtual fence in the filter")
    @GetMapping("/locations/inconsistencies.csv")
    @Secured(ROLE_LOCATIONS_READ)
    public ResponseEntity<byte[]> inconsistencies(
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "until", required = false) String until,
            @RequestParam(name = "q", required = false) @Size(max = 100, message = "Busca grande demais.") String q,
            @RequestParam(name = "companyId", required = false) Integer companyId,
            @RequestParam(name = "departmentId", required = false) Integer departmentId) {
        CsvFileDTO file = locationsService.inconsistencies(
                new LocationsService.EmployeeQuery(from, until, q, companyId, departmentId, true),
                Credentials.current());
        return FileResponses.headers(CSV.toString(), "attachment", file.fileName(), null)
                .header("X-Lines", String.valueOf(file.lines()))
                .body(file.content().getBytes(StandardCharsets.UTF_8));
    }
}

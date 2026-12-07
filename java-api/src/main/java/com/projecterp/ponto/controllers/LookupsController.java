package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.JustificationSaveDTO;
import com.projecterp.ponto.dtos.persons.JustificationSavedDTO;
import com.projecterp.ponto.dtos.persons.LookupCreateDTO;
import com.projecterp.ponto.dtos.persons.LookupCreatedDTO;
import com.projecterp.ponto.dtos.persons.LookupsDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.persons.LookupsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * The lists of the person form (/api/lookups) and the justifications (/api/justifications: punch | allowance).
 * Contract old -> new: docs/contrato/persons.md.
 */
@RestController
@Log4j2
@RequiredArgsConstructor
public class LookupsController {
    private static final String CREATABLE =
            "departments|costCenters|jobTitles|calendars|lateTolerances|overtimeTolerances|locations";
    private static final String JUSTIFICATION = "punch|allowance";

    private final LookupsService lookupsService;

    @Operation(summary = "The lists of the person form (companies limited to the caller's)")
    @GetMapping("/api/lookups")
    @Secured(ROLE_PERSONS_READ)
    public LookupsDTO lookups() {
        return lookupsService.lookups(Credentials.current());
    }

    @Operation(summary = "Adds an item to a list of the person form")
    @PostMapping("/api/lookups/{type:" + CREATABLE + "}")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_PERSONS_WRITE)
    public LookupCreatedDTO createLookup(@PathVariable("type") String type, @RequestBody @Valid LookupCreateDTO body) {
        return lookupsService.create(type, body, Credentials.current());
    }

    @Operation(summary = "Allowance justifications (the list of the allowance screens)")
    @GetMapping("/api/justifications")
    @Secured(ROLE_PERSONS_READ)
    public List<JustificationDTO> allowanceJustifications() {
        return lookupsService.justifications("allowance");
    }

    @Operation(summary = "Justifications of a type")
    @GetMapping("/api/justifications/{type:" + JUSTIFICATION + "}")
    @Secured(ROLE_PERSONS_READ)
    public List<JustificationDTO> justifications(@PathVariable("type") String type) {
        return lookupsService.justifications(type);
    }

    @Operation(summary = "Creates a justification (an existing description is returned, not repeated)")
    @PostMapping("/api/justifications/{type:" + JUSTIFICATION + "}")
    @Secured(ROLE_PERSONS_WRITE)
    public JustificationSavedDTO createJustification(
            @PathVariable("type") String type, @RequestBody @Valid JustificationSaveDTO body) {
        return lookupsService.createJustification(type, body, Credentials.current());
    }

    @Operation(summary = "Renames a justification")
    @PutMapping("/api/justifications/{type:" + JUSTIFICATION + "}/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public MessageDTO updateJustification(
            @PathVariable("type") String type,
            @PathVariable("id") int id,
            @RequestBody @Valid JustificationSaveDTO body) {
        return lookupsService.updateJustification(type, id, body, Credentials.current());
    }

    @Operation(summary = "Deletes a justification (what was posted with it keeps the reason)")
    @DeleteMapping("/api/justifications/{type:" + JUSTIFICATION + "}/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public MessageDTO deleteJustification(@PathVariable("type") String type, @PathVariable("id") int id) {
        return lookupsService.deleteJustification(type, id, Credentials.current());
    }
}

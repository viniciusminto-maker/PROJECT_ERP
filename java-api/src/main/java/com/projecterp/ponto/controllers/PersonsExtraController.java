package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;

import com.projecterp.ponto.dtos.personsextra.AlertsMessageDTO;
import com.projecterp.ponto.dtos.personsextra.SituationSaveDTO;
import com.projecterp.ponto.dtos.personsextra.SituationsDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.personsextra.SituationsService;
import com.projecterp.ponto.services.personsextra.WorkdayService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Complements of a person's registration: the workday (schedule or roster) with its timeline, and vacation / leaves /
 * dismissal. Contract old -> new: docs/contrato/persons-extra.md.
 */
@RestController
@RequestMapping("/api/persons/{personId:\\d+}")
@Log4j2
@RequiredArgsConstructor
public class PersonsExtraController {
    private final WorkdayService workdayService;
    private final SituationsService situationsService;

    /* ---------------- workday ---------------- */

    @Operation(summary = "The person's workday now, its timeline (newest first) and the timeline alerts")
    @GetMapping("/workday")
    @Secured(ROLE_PERSONS_READ)
    public WorkdayDTO workday(@PathVariable("personId") int personId) {
        return workdayService.get(personId, Credentials.current());
    }

    @Operation(
            summary = "Includes a validity (409 CONFIRMATION_REQUIRED with the preview when it adjusts the timeline)")
    @PostMapping("/workday")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_PERSONS_WRITE)
    public WorkdaySaveResultDTO includeValidity(
            @PathVariable("personId") int personId, @RequestBody @Valid WorkdaySaveDTO body) {
        return workdayService.save(personId, null, body, Credentials.current());
    }

    @Operation(summary = "Edits a validity (409 CONFIRMATION_REQUIRED with the preview when it adjusts the timeline)")
    @PutMapping("/workday/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public WorkdaySaveResultDTO editValidity(
            @PathVariable("personId") int personId,
            @PathVariable("id") int id,
            @RequestBody @Valid WorkdaySaveDTO body) {
        return workdayService.save(personId, id, body, Credentials.current());
    }

    @Operation(summary = "Changes the schedule/roster from a date on (confirmed on its own; used by the registration)")
    @PutMapping("/workday")
    @Secured(ROLE_PERSONS_WRITE)
    public WorkdaySaveResultDTO changeFrom(
            @PathVariable("personId") int personId, @RequestBody @Valid WorkdaySaveDTO body) {
        return workdayService.changeFrom(personId, body, Credentials.current());
    }

    @Operation(summary = "Deletes a validity (without confirm=true: 409 CONFIRMATION_REQUIRED with the preview)")
    @DeleteMapping("/workday/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public AlertsMessageDTO deleteValidity(
            @PathVariable("personId") int personId,
            @PathVariable("id") int id,
            @RequestParam(name = "confirm", defaultValue = "false") boolean confirm) {
        return workdayService.delete(personId, id, confirm, Credentials.current());
    }

    /* ---------------- vacation, leaves, dismissal ---------------- */

    @Operation(summary = "The situation types and the person's situations")
    @GetMapping("/situations")
    @Secured(ROLE_PERSONS_READ)
    public SituationsDTO situations(@PathVariable("personId") int personId) {
        return situationsService.list(personId, Credentials.current());
    }

    @Operation(summary = "Launches vacation, a leave or the dismissal")
    @PostMapping("/situations")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_PERSONS_WRITE)
    public AlertsMessageDTO createSituation(
            @PathVariable("personId") int personId, @RequestBody @Valid SituationSaveDTO body) {
        return situationsService.create(personId, body, Credentials.current());
    }

    @Operation(summary = "Changes a situation")
    @PutMapping("/situations/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public AlertsMessageDTO updateSituation(
            @PathVariable("personId") int personId,
            @PathVariable("id") int id,
            @RequestBody @Valid SituationSaveDTO body) {
        return situationsService.update(personId, id, body, Credentials.current());
    }

    @Operation(summary = "Excludes a situation (a dismissal excluded makes the person active again)")
    @DeleteMapping("/situations/{id:\\d+}")
    @Secured(ROLE_PERSONS_WRITE)
    public AlertsMessageDTO deleteSituation(@PathVariable("personId") int personId, @PathVariable("id") int id) {
        return situationsService.delete(personId, id, Credentials.current());
    }
}

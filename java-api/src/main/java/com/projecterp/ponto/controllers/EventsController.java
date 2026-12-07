package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_WRITE;

import com.projecterp.ponto.dtos.events.EventDetailDTO;
import com.projecterp.ponto.dtos.events.EventListDTO;
import com.projecterp.ponto.dtos.events.EventResultDTO;
import com.projecterp.ponto.dtos.events.EventSaveDTO;
import com.projecterp.ponto.dtos.events.SummaryDTO;
import com.projecterp.ponto.dtos.events.SummarySaveDTO;
import com.projecterp.ponto.services.events.EventsService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Registrations -> Events (event registrations with nature and summary/payroll event) and the summary/payroll events.
 * Contract old -> new: docs/contrato/events.md.
 */
@RestController
@RequestMapping("/api/registrations")
@Log4j2
@RequiredArgsConstructor
public class EventsController {
    private final EventsService eventsService;

    @Operation(summary = "Event natures and the events that are not deleted")
    @GetMapping("/eventRegistrations")
    @Secured(ROLE_REGISTRATIONS_READ)
    public EventListDTO list() {
        return eventsService.list();
    }

    @Operation(summary = "An event with its nature and summary/payroll event")
    @GetMapping("/eventRegistrations/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public EventDetailDTO getById(@PathVariable("id") int id) {
        return eventsService.get(id);
    }

    @Operation(summary = "Creates an event")
    @PostMapping("/eventRegistrations")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public EventResultDTO create(@RequestBody @Valid EventSaveDTO body) {
        return eventsService.create(body);
    }

    @Operation(summary = "Saves an event")
    @PutMapping("/eventRegistrations/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public EventResultDTO update(@PathVariable("id") int id, @RequestBody @Valid EventSaveDTO body) {
        return eventsService.update(id, body);
    }

    @Operation(summary = "Deletes (marks as deleted) an event no parameter or overtime table uses")
    @DeleteMapping("/eventRegistrations/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public EventResultDTO delete(@PathVariable("id") int id) {
        return eventsService.delete(id);
    }

    @Operation(summary = "Summary/payroll events")
    @GetMapping("/summaries")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<SummaryDTO> summaries() {
        return eventsService.summaries();
    }

    @Operation(summary = "Creates (no id) or saves (id) a summary/payroll event")
    @PostMapping("/summaries")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public EventResultDTO saveSummary(@RequestBody @Valid SummarySaveDTO body) {
        return eventsService.saveSummary(body);
    }
}

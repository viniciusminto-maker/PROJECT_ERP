package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_WRITE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.RosterDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSaveDTO;
import com.projecterp.ponto.dtos.personsextra.RosterSummaryDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.personsextra.RostersService;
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

/* Rosters (Registrations -> Rosters). Contract old -> new: docs/contrato/persons-extra.md. */
@RestController
@RequestMapping("/api/registrations/rosters")
@Log4j2
@RequiredArgsConstructor
public class RostersController {
    private final RostersService rostersService;

    @Operation(summary = "Rosters with their active employees")
    @GetMapping
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<RosterSummaryDTO> list() {
        return rostersService.list();
    }

    @Operation(summary = "A roster with its day sequence")
    @GetMapping("/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public RosterDTO getById(@PathVariable("id") int id) {
        return rostersService.getById(id);
    }

    @Operation(summary = "Creates a roster")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO create(@RequestBody @Valid RosterSaveDTO body) {
        return rostersService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves a roster and its whole day sequence")
    @PutMapping("/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO update(@PathVariable("id") int id, @RequestBody @Valid RosterSaveDTO body) {
        return rostersService.update(id, body, Credentials.current());
    }

    @Operation(summary = "Deletes a roster no active person uses")
    @DeleteMapping("/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public MessageDTO delete(@PathVariable("id") int id) {
        return rostersService.delete(id, Credentials.current());
    }
}

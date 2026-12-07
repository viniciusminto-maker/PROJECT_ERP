package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_PEOPLE_MANAGER_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PEOPLE_MANAGER_WRITE;

import com.projecterp.ponto.dtos.common.FaceRemovedDTO;
import com.projecterp.ponto.dtos.peoplemanager.GrantRequestDTO;
import com.projecterp.ponto.dtos.peoplemanager.ManagedEmployeeDTO;
import com.projecterp.ponto.dtos.peoplemanager.ManagerGrantDTO;
import com.projecterp.ponto.dtos.peoplemanager.ManagerGrantRequestDTO;
import com.projecterp.ponto.dtos.peoplemanager.PeopleManagerDTO;
import com.projecterp.ponto.dtos.peoplemanager.PeopleManagerUpdateDTO;
import com.projecterp.ponto.dtos.peoplemanager.PhotoDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.peoplemanager.PeopleManagerService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

/*
 * People manager (PE-13). Panel: whether an employee is a people manager, mark/unmark. Device (paired app): the grant
 * of the manager recognized by the face, the employees it reaches, a thumbnail and removing a face. The face itself is
 * registered at POST /api/sync/faces/registration (persons module), which checks the grant through this service.
 * Contract old -> new: docs/contrato/people-manager.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class PeopleManagerController {
    private final PeopleManagerService peopleManagerService;

    @Operation(summary = "Whether the employee is a people manager")
    @GetMapping("/persons/{id:\\d+}/peopleManager")
    @Secured(ROLE_PEOPLE_MANAGER_READ)
    public PeopleManagerDTO get(@PathVariable("id") long id) {
        return peopleManagerService.get(id, Credentials.current());
    }

    @Operation(summary = "Marks or unmarks the employee as people manager (unmarking cancels its grants)")
    @PutMapping("/persons/{id:\\d+}/peopleManager")
    @Secured(ROLE_PEOPLE_MANAGER_WRITE)
    public PeopleManagerDTO set(@PathVariable("id") long id, @RequestBody @Valid PeopleManagerUpdateDTO body) {
        return peopleManagerService.set(id, body.manager(), Credentials.current());
    }

    @Operation(summary = "7-day grant of the manager whose face the server just checked (X-Colaborador)")
    @PostMapping("/app/persons/manager")
    @Secured(ROLE_DEVICE)
    public ManagerGrantDTO grant(@RequestBody @Valid ManagerGrantRequestDTO body) {
        return peopleManagerService.allow(body.employeeId() == null ? 0 : body.employeeId(), Credentials.current());
    }

    @Operation(summary = "Active employees the grant reaches (no photo)")
    @PostMapping("/app/persons/list")
    @Secured(ROLE_DEVICE)
    public List<ManagedEmployeeDTO> employees(@RequestBody @Valid GrantRequestDTO body) {
        return peopleManagerService.employees(body.grant(), Credentials.current());
    }

    @Operation(summary = "A 96 px thumbnail of the employee for the manager's list")
    @PostMapping("/app/persons/photo")
    @Secured(ROLE_DEVICE)
    public PhotoDTO photo(@RequestBody @Valid GrantRequestDTO body) {
        return peopleManagerService.photo(body.grant(), employee(body), Credentials.current());
    }

    @Operation(summary = "Removes the photo and the face of the employee")
    @PostMapping("/sync/faces/remove")
    @Secured(ROLE_DEVICE)
    public FaceRemovedDTO removeFace(@RequestBody @Valid GrantRequestDTO body) {
        return peopleManagerService.removeFace(body.grant(), employee(body), Credentials.current());
    }

    private static long employee(GrantRequestDTO body) {
        return body.employeeId() == null ? 0 : body.employeeId();
    }
}

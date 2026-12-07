package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_WRITE;

import com.projecterp.ponto.dtos.classhours.ClassHourDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourResultDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourSaveDTO;
import com.projecterp.ponto.dtos.classhours.ClassLaunchDTO;
import com.projecterp.ponto.dtos.classhours.ClassLaunchResultDTO;
import com.projecterp.ponto.dtos.classhours.LinkablePersonDTO;
import com.projecterp.ponto.dtos.classhours.TeacherClassDTO;
import com.projecterp.ponto.dtos.classhours.TeacherDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.classhours.ClassHoursService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Registrations -> Class hours (hs_tb_02020) and the classes of a teacher (hs_tb_01177). Contract old -> new:
 * docs/contrato/class-hours.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class ClassHoursController {
    private final ClassHoursService classHoursService;

    @Operation(summary = "Class hours, by start time")
    @GetMapping("/registrations/classHours")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<ClassHourDTO> list() {
        return classHoursService.list();
    }

    @Operation(summary = "Creates a class hour")
    @PostMapping("/registrations/classHours")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public ClassHourResultDTO create(@RequestBody @Valid ClassHourSaveDTO body) {
        return classHoursService.create(body);
    }

    @Operation(summary = "Saves a class hour")
    @PutMapping("/registrations/classHours/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public ClassHourResultDTO update(@PathVariable("id") int id, @RequestBody @Valid ClassHourSaveDTO body) {
        return classHoursService.update(id, body);
    }

    @Operation(summary = "Deletes a class hour that no teacher class uses")
    @DeleteMapping("/registrations/classHours/{id:\\d+}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public ClassHourResultDTO delete(@PathVariable("id") int id) {
        return classHoursService.delete(id);
    }

    @Operation(summary = "Who gives this class hour from today on")
    @GetMapping("/registrations/classHours/{id:\\d+}/teachers")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<TeacherDTO> teachers(@PathVariable("id") int id) {
        return classHoursService.teachers(id, Credentials.current());
    }

    @Operation(summary = "Active employees that can be linked to a class hour, teachers first")
    @GetMapping("/registrations/classHours/persons")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<LinkablePersonDTO> linkablePeople() {
        return classHoursService.linkablePeople(Credentials.current());
    }

    @Operation(summary = "Classes of a teacher in a period")
    @GetMapping("/persons/{personId:\\d+}/classes")
    @Secured(ROLE_PERSONS_READ)
    public List<TeacherClassDTO> classes(
            @PathVariable("personId") int personId,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "until", required = false) String until) {
        return classHoursService.classesOf(personId, from, until, Credentials.current());
    }

    @Operation(summary = "Launches classes for a teacher (loose dates or period + week days)")
    @PostMapping("/persons/{personId:\\d+}/classes")
    @Secured(ROLE_PERSONS_WRITE)
    public ClassLaunchResultDTO launch(
            @PathVariable("personId") int personId, @RequestBody @Valid ClassLaunchDTO body) {
        return classHoursService.launch(personId, body, Credentials.current());
    }

    @Operation(summary = "Removes one class (id) or the classes of a period (optionally of one class hour)")
    @DeleteMapping("/persons/{personId:\\d+}/classes")
    @Secured(ROLE_PERSONS_WRITE)
    public ClassHourResultDTO deleteClasses(
            @PathVariable("personId") int personId,
            @RequestParam(name = "id", required = false) Integer id,
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "until", required = false) String until,
            @RequestParam(name = "classHourId", required = false) Integer classHourId) {
        return classHoursService.deleteClasses(personId, id, from, until, classHourId, Credentials.current());
    }
}

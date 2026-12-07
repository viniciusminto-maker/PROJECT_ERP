package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;
import static com.projecterp.ponto.utils.Roles.ROLE_USER;

import com.projecterp.ponto.dtos.messages.AppMessageDTO;
import com.projecterp.ponto.dtos.messages.EmployeeMessageDTO;
import com.projecterp.ponto.dtos.messages.MessageCreatedDTO;
import com.projecterp.ponto.dtos.messages.MessageSaveDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.messages.MessagesService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Messages to an employee in the app: written in the person registration (panel) and read by the app (device token,
 * with the employee credential) before the punch confirmation. Contract old -> new: docs/contrato/messages.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class MessagesController {
    private final MessagesService messagesService;

    @Operation(summary = "The last 100 messages of a person, active first")
    @GetMapping("/persons/{personId:\\d+}/messages")
    @Secured(ROLE_PERSONS_READ)
    public List<EmployeeMessageDTO> ofPerson(@PathVariable("personId") int personId) {
        return messagesService.ofPerson(personId, Credentials.current());
    }

    @Operation(summary = "Writes a message the app shows before the punch confirmation")
    @PostMapping("/persons/{personId:\\d+}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_PERSONS_WRITE)
    public MessageCreatedDTO create(@PathVariable("personId") int personId, @RequestBody @Valid MessageSaveDTO body) {
        return messagesService.create(personId, body, Credentials.current());
    }

    @Operation(summary = "Deactivates a message (the history of when it was seen stays)")
    @DeleteMapping("/persons/messages/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Secured(ROLE_PERSONS_WRITE)
    public void deactivate(@PathVariable("id") int id) {
        messagesService.deactivate(id, Credentials.current());
    }

    @Operation(summary = "App: messages active now for the employee (and the records of the same CPF)")
    @GetMapping("/app/messages")
    @Secured({ROLE_DEVICE, ROLE_USER})
    public List<AppMessageDTO> forApp(
            @RequestParam(name = "personId") @Positive(message = "Colaborador inválido.") int personId) {
        return messagesService.activeForApp(personId, Credentials.current());
    }

    @Operation(summary = "App: the employee saw the message")
    @PostMapping("/app/messages/{id:\\d+}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Secured({ROLE_DEVICE, ROLE_USER})
    public void markRead(@PathVariable("id") int id) {
        messagesService.markRead(id);
    }
}

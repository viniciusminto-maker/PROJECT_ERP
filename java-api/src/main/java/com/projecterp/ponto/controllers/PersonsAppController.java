package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_PERSONS_WRITE;
import static com.projecterp.ponto.utils.Roles.ROLE_USER;

import com.projecterp.ponto.dtos.persons.CpfPersonDTO;
import com.projecterp.ponto.dtos.persons.CpfQueryDTO;
import com.projecterp.ponto.dtos.persons.DeviceLoginDTO;
import com.projecterp.ponto.dtos.persons.FaceGrantDTO;
import com.projecterp.ponto.dtos.persons.FaceRegistrationDTO;
import com.projecterp.ponto.dtos.persons.FaceSaveResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.persons.DeviceAccessService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/*
 * Persons in the app (paired device): grant for registering faces offline (issued to a panel user), the face registered
 * offline, the logins a device accepts offline and the lookup by CPF. Contract old -> new: docs/contrato/persons.md.
 */
@RestController
@Log4j2
@RequiredArgsConstructor
public class PersonsAppController {
    private final DeviceAccessService deviceAccessService;

    @Operation(summary = "Grant (30 days) for the app to register faces without internet")
    @PostMapping("/api/app/faces/authorization")
    @Secured(ROLE_PERSONS_WRITE)
    public FaceGrantDTO faceGrant() {
        return deviceAccessService.faceGrant(Credentials.current());
    }

    @Operation(summary = "A face registered offline in the app (grant of the HR or of the people manager)")
    @PostMapping("/api/sync/faces/registration")
    @Secured({ROLE_DEVICE, ROLE_USER})
    public FaceSaveResultDTO registerFace(@RequestBody @Valid FaceRegistrationDTO body) {
        return deviceAccessService.registerOffline(body, Credentials.current());
    }

    @Operation(summary = "The logins the device may accept offline (no password verifier)")
    @GetMapping("/api/sync/admins")
    @Secured(ROLE_DEVICE)
    public List<DeviceLoginDTO> deviceLogins() {
        return deviceAccessService.deviceLogins(Credentials.current());
    }

    @Operation(summary = "The person of a CPF (active records), at most 10 lookups a minute")
    @PostMapping("/api/app/cpf")
    @Secured({ROLE_DEVICE, ROLE_USER})
    public CpfPersonDTO byCpf(@RequestBody @Valid CpfQueryDTO body) {
        return deviceAccessService.byCpf(body.cpf(), Credentials.current());
    }
}

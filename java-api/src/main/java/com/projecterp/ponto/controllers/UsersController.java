package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_MASTER;
import static com.projecterp.ponto.utils.Roles.ROLE_USERS_MANAGE;
import static com.projecterp.ponto.utils.Roles.ROLE_WAREHOUSE_CREDENTIAL_ISSUE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.users.NewPasswordDTO;
import com.projecterp.ponto.dtos.users.NewPasswordRequestDTO;
import com.projecterp.ponto.dtos.users.UserCreateDTO;
import com.projecterp.ponto.dtos.users.UserCreatedDTO;
import com.projecterp.ponto.dtos.users.UserUpdateDTO;
import com.projecterp.ponto.dtos.users.UsersPageDTO;
import com.projecterp.ponto.dtos.users.WarehouseCredentialDTO;
import com.projecterp.ponto.dtos.users.WarehouseCredentialRequestDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.auth.MfaService;
import com.projecterp.ponto.services.users.DevicesService;
import com.projecterp.ponto.services.users.UsersService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Panel users (Settings -> Users): list, create, change, temporary password, deactivate, reactivate, turn the
 * authenticator off (master), and the warehouse credential of the offline app. Who manages whom: UsersService.
 * Contract old -> new: docs/contrato/users.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class UsersController {
    private final UsersService usersService;
    private final DevicesService devicesService;
    private final MfaService mfaService;

    @Operation(summary = "Users the caller may manage, the tenants it may choose and whether it is an administrator")
    @GetMapping("/users")
    @Secured(ROLE_USERS_MANAGE)
    public UsersPageDTO list() {
        return usersService.list(Credentials.current());
    }

    @Operation(summary = "Creates a user with a temporary password (typed or generated)")
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_USERS_MANAGE)
    public UserCreatedDTO create(@RequestBody @Valid UserCreateDTO body) {
        return usersService.create(body, Credentials.current());
    }

    @Operation(summary = "Changes tenant, administrator flag, 'manage users' and the released companies")
    @PutMapping("/users/{id:\\d+}")
    @Secured(ROLE_USERS_MANAGE)
    public MessageDTO update(@PathVariable("id") int id, @RequestBody @Valid UserUpdateDTO body) {
        return usersService.update(id, body, Credentials.current());
    }

    @Operation(summary = "Sets a temporary password (a non-administrator confirms their own password and types it)")
    @PostMapping("/users/{id:\\d+}/newPassword")
    @Secured(ROLE_USERS_MANAGE)
    public NewPasswordDTO newPassword(@PathVariable("id") int id, @RequestBody @Valid NewPasswordRequestDTO body) {
        return usersService.newPassword(id, body, Credentials.current());
    }

    @Operation(summary = "Deactivates a user and ends its sessions")
    @DeleteMapping("/users/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Secured(ROLE_USERS_MANAGE)
    public void deactivate(@PathVariable("id") int id) {
        usersService.deactivate(id, Credentials.current());
    }

    @Operation(summary = "Reactivates a user (same password as before)")
    @PostMapping("/users/{id:\\d+}/reactivate")
    @Secured(ROLE_USERS_MANAGE)
    public MessageDTO reactivate(@PathVariable("id") int id) {
        return usersService.reactivate(id, Credentials.current());
    }

    @Operation(summary = "The master turns off the authenticator of someone who lost the phone")
    @PostMapping("/users/{id:\\d+}/disableMfa")
    @Secured(ROLE_MASTER)
    public MessageDTO disableMfa(@PathVariable("id") int id) {
        return mfaService.disableByMaster(id, Credentials.current());
    }

    @Operation(summary = "A 30-day credential of this user for the offline warehouse app on a paired device")
    @PostMapping("/app/warehouse/credential")
    @Secured(ROLE_WAREHOUSE_CREDENTIAL_ISSUE)
    public WarehouseCredentialDTO warehouseCredential(@RequestBody @Valid WarehouseCredentialRequestDTO body) {
        return devicesService.warehouseCredential(body.deviceToken(), Credentials.current());
    }
}

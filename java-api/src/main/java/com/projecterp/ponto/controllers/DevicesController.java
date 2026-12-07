package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_DEVICES_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_USERS_MANAGE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.devices.DeviceCreateDTO;
import com.projecterp.ponto.dtos.devices.DeviceCreatedDTO;
import com.projecterp.ponto.dtos.devices.DeviceDTO;
import com.projecterp.ponto.dtos.devices.DeviceQrResponseDTO;
import com.projecterp.ponto.security.ClientRequest;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.users.DevicesService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Paired devices of the app (Settings -> Devices): list, create (QR code), deactivate, reactivate and show the QR again.
 * Contract old -> new: docs/contrato/users.md.
 */
@RestController
@RequestMapping("/api/devices")
@Log4j2
@RequiredArgsConstructor
public class DevicesController {
    private final DevicesService devicesService;

    @Operation(summary = "Devices the caller reaches (tenant, companies)")
    @GetMapping
    @Secured(ROLE_DEVICES_READ)
    public List<DeviceDTO> list() {
        return devicesService.list(Credentials.current());
    }

    @Operation(summary = "Creates a device and returns its QR code (API address + device token)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_USERS_MANAGE)
    public DeviceCreatedDTO create(@RequestBody @Valid DeviceCreateDTO body) {
        return devicesService.create(body, Credentials.current(), ClientRequest.host(), ClientRequest.protocol());
    }

    @Operation(summary = "Deactivates a device (its token stops working)")
    @DeleteMapping("/{id:\\d+}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Secured(ROLE_USERS_MANAGE)
    public void deactivate(@PathVariable("id") int id) {
        devicesService.deactivate(id, Credentials.current());
    }

    @Operation(summary = "Reactivates a device (the QR it has works again)")
    @PostMapping("/{id:\\d+}/reactivate")
    @Secured(ROLE_USERS_MANAGE)
    public MessageDTO reactivate(@PathVariable("id") int id) {
        return devicesService.reactivate(id, Credentials.current());
    }

    @Operation(summary = "Shows the QR code of a device again")
    @PostMapping("/{id:\\d+}/qr")
    @Secured(ROLE_USERS_MANAGE)
    public DeviceQrResponseDTO qr(@PathVariable("id") int id) {
        return new DeviceQrResponseDTO(
                devicesService.qr(id, Credentials.current(), ClientRequest.host(), ClientRequest.protocol()));
    }
}

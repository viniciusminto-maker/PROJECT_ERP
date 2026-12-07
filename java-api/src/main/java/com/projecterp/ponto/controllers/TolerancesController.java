package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_REGISTRATIONS_WRITE;

import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceSaveDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.personsextra.TolerancesService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Late (type late) and overtime (type overtime) tolerances, Registrations -> Tolerances. Contract old -> new:
 * docs/contrato/persons-extra.md.
 */
@RestController
@RequestMapping("/api/registrations/tolerances")
@Log4j2
@RequiredArgsConstructor
public class TolerancesController {
    private final TolerancesService tolerancesService;

    @Operation(summary = "The tolerances of the type, by code")
    @GetMapping("/{type:late|overtime}")
    @Secured(ROLE_REGISTRATIONS_READ)
    public List<ToleranceDTO> list(@PathVariable("type") String type) {
        return tolerancesService.list(TolerancesService.type(type));
    }

    @Operation(summary = "Creates (without id) or saves (with id) a tolerance")
    @PostMapping("/{type:late|overtime}")
    @Secured(ROLE_REGISTRATIONS_WRITE)
    public SaveResultDTO save(@PathVariable("type") String type, @RequestBody @Valid ToleranceSaveDTO body) {
        return tolerancesService.save(TolerancesService.type(type), body, Credentials.current());
    }
}

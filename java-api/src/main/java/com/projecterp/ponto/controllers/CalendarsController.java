package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_CALENDARS_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_CALENDARS_WRITE;

import com.projecterp.ponto.dtos.calendars.CalendarDetailDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveResultDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.dtos.calendars.HolidaySuggestionsDTO;
import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.calendars.CalendarsService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.annotation.Secured;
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
 * Holiday calendars (Registrations -> Calendars). ml-7 pilot of the new pattern: @RestController, @Secured on every
 * endpoint, DTOs in English validated with @Valid, no try/catch (GlobalExceptionHandler). Contract old -> new:
 * docs/contrato/calendars.md.
 */
@RestController
@RequestMapping("/api/registrations/calendars")
@Log4j2
@RequiredArgsConstructor
public class CalendarsController {
    private final CalendarsService calendarsService;

    @Operation(summary = "Calendars with their holiday count and active employees")
    @GetMapping
    @Secured(ROLE_CALENDARS_READ)
    public List<CalendarSummaryDTO> list() {
        return calendarsService.list();
    }

    @Operation(summary = "Up to 30 cities whose name contains q (at least 2 characters)")
    @GetMapping("/cities")
    @Secured(ROLE_CALENDARS_READ)
    public List<CityDTO> cities(
            @RequestParam(name = "q", defaultValue = "") @Size(max = 100, message = "Busca grande demais.") String q) {
        return calendarsService.cities(q);
    }

    @Operation(summary = "Holidays to suggest for a city (this year and the next two)")
    @GetMapping("/suggestions")
    @Secured(ROLE_CALENDARS_READ)
    public HolidaySuggestionsDTO suggestions(
            @RequestParam(name = "cityId", required = false) @Positive(message = "Cidade inválida.") Integer cityId,
            @RequestParam(name = "carnival", defaultValue = "false") boolean carnival) {
        return calendarsService.suggestions(cityId, carnival);
    }

    @Operation(summary = "A calendar and its holidays")
    @GetMapping("/{id:\\d+}")
    @Secured(ROLE_CALENDARS_READ)
    public CalendarDetailDTO getById(@PathVariable("id") int id) {
        return calendarsService.getById(id);
    }

    @Operation(summary = "Creates a calendar with its holidays")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Secured(ROLE_CALENDARS_WRITE)
    public CalendarSaveResultDTO create(@RequestBody @Valid CalendarSaveDTO body) {
        return calendarsService.create(body, Credentials.current());
    }

    @Operation(summary = "Saves the name and the whole holiday list of a calendar")
    @PutMapping("/{id:\\d+}")
    @Secured(ROLE_CALENDARS_WRITE)
    public CalendarSaveResultDTO update(@PathVariable("id") int id, @RequestBody @Valid CalendarSaveDTO body) {
        return calendarsService.update(id, body, Credentials.current());
    }
}

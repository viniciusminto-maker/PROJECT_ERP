package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.classhours.ClassHourResultDTO;
import com.projecterp.ponto.dtos.events.EventListDTO;
import com.projecterp.ponto.dtos.locations.CsvFileDTO;
import com.projecterp.ponto.dtos.messages.AppMessageDTO;
import com.projecterp.ponto.enums.MessageMode;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.classhours.ClassHoursService;
import com.projecterp.ponto.services.events.EventsService;
import com.projecterp.ponto.services.locations.LocationsService;
import com.projecterp.ponto.services.messages.MessagesService;
import com.projecterp.ponto.utils.Roles;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/*
 * Class hours, events, messages and locations through the whole Spring context WITHOUT a database: routes, roles, device
 * access, status codes and the CSV download. Services mocked; credentials set as the authentication filter would.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RegistrationsGroupWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ClassHoursService classHoursService;

    @MockitoBean
    EventsService eventsService;

    @MockitoBean
    MessagesService messagesService;

    @MockitoBean
    LocationsService locationsService;

    private static Authentication as(Set<String> roles, boolean device) {
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                null,
                false,
                device,
                device ? 3L : null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false);
    }

    private static Authentication device() {
        return as(Roles.forDevice(false), true);
    }

    @Test
    void withoutCredentials401() throws Exception {
        mvc.perform(get("/api/registrations/classHours"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
    }

    @Test
    void createClassHourAnswers201AndARuleAnswers422() throws Exception {
        when(classHoursService.create(any())).thenReturn(new ClassHourResultDTO(9, "Hora-aula cadastrada."));
        mvc.perform(post("/api/registrations/classHours")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":971,\"description\":\"1ª aula\",\"start\":\"07:00\",\"end\":\"07:50\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.message").value("Hora-aula cadastrada."));
        when(classHoursService.delete(5))
                .thenThrow(new BusinessException("Esta hora-aula está em 2 aula(s) de professores."));
        mvc.perform(delete("/api/registrations/classHours/5").with(authentication(panelUser())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }

    @Test
    void deviceReachesOnlyTheAppMessages() throws Exception {
        when(messagesService.activeForApp(eq(5), any()))
                .thenReturn(List.of(new AppMessageDTO(1, "Oi", MessageMode.ONCE, 10)));
        mvc.perform(get("/api/app/messages").param("personId", "5").with(authentication(device())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].mode").value("once"))
                .andExpect(jsonPath("$[0].durationSeconds").value(10));
        mvc.perform(post("/api/app/messages/1/read").with(authentication(device())))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/persons/5/messages").with(authentication(device())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
        mvc.perform(get("/api/registrations/eventRegistrations").with(authentication(device())))
                .andExpect(status().isForbidden());
    }

    @Test
    void appMessagesNeedThePerson() throws Exception {
        mvc.perform(get("/api/app/messages").with(authentication(device())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }

    @Test
    void eventsListCarriesTheNatures() throws Exception {
        when(eventsService.list()).thenReturn(new EventListDTO(EventsService.natures(), List.of()));
        mvc.perform(get("/api/registrations/eventRegistrations").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[0].code").value("DN"))
                .andExpect(jsonPath("$.categories[4].sign").value("-"));
    }

    @Test
    void deactivatingAMessageAnswers204() throws Exception {
        mvc.perform(delete("/api/persons/messages/3").with(authentication(panelUser())))
                .andExpect(status().isNoContent());
    }

    @Test
    void inconsistenciesSpreadsheetIsADownload() throws Exception {
        when(locationsService.inconsistencies(any(), any()))
                .thenReturn(new CsvFileDTO("inconsistencias_local_20261101_20261130.csv", 0, "﻿Colaborador"));
        mvc.perform(get("/api/locations/inconsistencies.csv").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string(
                                "Content-Disposition",
                                "attachment; filename=\"inconsistencias_local_20261101_20261130.csv\""))
                .andExpect(header().string("X-Lines", "0"));
    }

    @Test
    void classesOfATeacherNeedAValidPath() throws Exception {
        when(classHoursService.classesOf(anyInt(), any(), any(), any())).thenReturn(List.of());
        mvc.perform(get("/api/persons/5/classes")
                        .param("from", "2030-03-01")
                        .param("until", "2030-03-31")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk());
    }
}

package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.registrations.CompanyDTO;
import com.projecterp.ponto.dtos.registrations.CompanySaveResultDTO;
import com.projecterp.ponto.dtos.registrations.FileDTO;
import com.projecterp.ponto.dtos.registrations.SimpleParameterSaveResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.registrations.CompaniesService;
import com.projecterp.ponto.services.registrations.OvertimeTablesService;
import com.projecterp.ponto.services.registrations.ParametersService;
import com.projecterp.ponto.services.registrations.RegistrationLookupsService;
import com.projecterp.ponto.services.registrations.SchedulesService;
import com.projecterp.ponto.services.registrations.SimpleParameterService;
import com.projecterp.ponto.utils.Roles;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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

/* Registrations routes on the whole Spring context without a database (services mocked), as CalendarsWebTest. */
@SpringBootTest
@AutoConfigureMockMvc
class RegistrationsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    RegistrationLookupsService lookupsService;

    @MockitoBean
    CompaniesService companiesService;

    @MockitoBean
    SchedulesService schedulesService;

    @MockitoBean
    OvertimeTablesService overtimeTablesService;

    @MockitoBean
    ParametersService parametersService;

    @MockitoBean
    SimpleParameterService simpleParameterService;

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
                null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false);
    }

    private static CompanyDTO company() {
        return new CompanyDTO(
                7,
                1,
                "MATRIZ LTDA",
                "",
                "CNPJ",
                "11.222.333/0001-81",
                "",
                "",
                "",
                "",
                "15910000",
                "RUA A",
                "10",
                "",
                "",
                3,
                "MONTE ALTO",
                "SP",
                "",
                "",
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 30),
                false,
                12L);
    }

    @Test
    void withoutCredentials401() throws Exception {
        mvc.perform(get("/api/registrations/companies"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
    }

    @Test
    void companiesListIsAnArrayInEnglish() throws Exception {
        when(companiesService.list(any())).thenReturn(List.of(company()));
        mvc.perform(get("/api/registrations/companies").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].legalName").value("MATRIZ LTDA"))
                .andExpect(jsonPath("$[0].periodStart").value("2026-11-01"))
                .andExpect(jsonPath("$[0].activeEmployeeCount").value(12));
    }

    @Test
    void deviceAndUserWithoutTheRoleAreRefused() throws Exception {
        mvc.perform(get("/api/registrations/schedules").with(authentication(as(Roles.forDevice(false), true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
        mvc.perform(get("/api/registrations/parameters").with(authentication(as(Set.of(Roles.ROLE_USER), false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void createAnswers201AndRuleErrors422WithTheFields() throws Exception {
        when(companiesService.create(any(), any()))
                .thenReturn(new CompanySaveResultDTO(9, "Empresa cadastrada com sucesso.", null));
        mvc.perform(post("/api/registrations/companies")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":2,\"legalName\":\"X\",\"document\":\"11222333000181\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.message").value("Empresa cadastrada com sucesso."));
        when(schedulesService.update(eq(5), any()))
                .thenThrow(new BusinessException(
                        "Informe o nome do horário.", "BUSINESS_RULE", Map.of("fields", List.of("description"))));
        mvc.perform(put("/api/registrations/schedules/5")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":1}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Informe o nome do horário."))
                .andExpect(jsonPath("$.details.fields[0]").value("description"));
    }

    @Test
    void usedByIsAnAttachment() throws Exception {
        when(lookupsService.usedBy(eq("roster"), eq(4), any()))
                .thenReturn(new FileDTO(
                        "colaboradores_roster_4.csv",
                        "text/csv; charset=utf-8",
                        "﻿Código escala".getBytes(StandardCharsets.UTF_8)));
        mvc.perform(get("/api/registrations/usedBy/roster/4").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(
                        header().string("Content-Disposition", "attachment; filename=\"colaboradores_roster_4.csv\""))
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    @Test
    void saveBodiesIgnoreTheIdAndDerivedFieldsTheScreenSendsBack() throws Exception {
        // the screen sends back what the GET answered (id, index/name of the days, event code/description): the
        // Save DTOs do not have them, and an unknown field must not fail the request (as before)
        when(schedulesService.create(any(), any())).thenReturn(new SaveResultDTO(4, "Horário cadastrado com sucesso."));
        mvc.perform(post("/api/registrations/schedules")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":99,\"code\":1,\"description\":\"X\",\"type\":\"workday\","
                                + "\"days\":[{\"index\":0,\"name\":\"Domingo\",\"type\":\"free\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4));
        when(parametersService.create(any(), any()))
                .thenReturn(new SaveResultDTO(5, "Parâmetro cadastrado com sucesso."));
        mvc.perform(post("/api/registrations/parameters")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":99,\"code\":2,\"description\":\"P\","
                                + "\"events\":{\"normalHours\":{\"eventId\":3,\"code\":1,\"description\":\"N\"}}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));
        mvc.perform(post("/api/registrations/parameters")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":2,\"description\":\"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"))
                .andExpect(jsonPath("$.details.fields[0].field").value("description"))
                .andExpect(jsonPath("$.details.fields[0].code").value("SIZE"));
    }

    @Test
    void wizardAndDeleteRoutes() throws Exception {
        when(simpleParameterService.save(any(), eq(0), any()))
                .thenReturn(new SimpleParameterSaveResultDTO(11, 30, "Parâmetro criado."));
        mvc.perform(post("/api/registrations/parameters/simple")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":30,\"description\":\"BANCO\",\"mode\":\"bank\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(30));
        when(parametersService.delete(anyInt()))
                .thenThrow(new BusinessException("Não é possível excluir: 2 pessoa(s) ativa(s) usam este parâmetro."));
        mvc.perform(delete("/api/registrations/parameters/3").with(authentication(panelUser())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"));
    }
}

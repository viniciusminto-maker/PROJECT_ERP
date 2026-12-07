package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.calendars.CalendarSaveResultDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.calendars.CalendarsService;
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
 * The whole Spring context WITHOUT a database (ml-7): Spring MVC, Spring Security, the error handler and the entry filter. The service is mocked; the credentials are set as the authentication filter would.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CalendarsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    CalendarsService calendarsService;

    private static Authentication as(Set<String> roles, boolean device, List<Integer> companies) {
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                companies,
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
        return as(Roles.forPanelUser(false, false), false, null);
    }

    @Test
    void withoutCredentials401() throws Exception {
        mvc.perform(get("/api/registrations/calendars"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void panelUserListsAndGetsTheSecurityHeaders() throws Exception {
        when(calendarsService.list()).thenReturn(List.of(new CalendarSummaryDTO(1, 1, "MONTE ALTO - SP", 12, 30)));
        mvc.perform(get("/api/registrations/calendars").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "SAMEORIGIN"))
                .andExpect(jsonPath("$[0].description").value("MONTE ALTO - SP"))
                .andExpect(jsonPath("$[0].holidayCount").value(12))
                .andExpect(jsonPath("$[0].activeEmployeeCount").value(30));
    }

    @Test
    void deviceIsRefused() throws Exception {
        mvc.perform(post("/api/registrations/calendars")
                        .with(authentication(as(Roles.forDevice(false), true, null)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void userWithoutTheRoleIsRefused() throws Exception {
        mvc.perform(get("/api/registrations/calendars").with(authentication(as(Set.of(Roles.ROLE_USER), false, null))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void createAnswers201() throws Exception {
        when(calendarsService.create(any(), any())).thenReturn(new CalendarSaveResultDTO(9, 3, "ok", 0));
        mvc.perform(post("/api/registrations/calendars")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"X\",\"holidays\":[{\"date\":\"2026-12-25\",\"description\":"
                                + "\"NATAL\",\"repeatsYearly\":true}],\"cityId\":7}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9))
                .andExpect(jsonPath("$.code").value(3));
    }

    @Test
    void invalidBodyAnswers400WithTheFields() throws Exception {
        mvc.perform(put("/api/registrations/calendars/5")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"X\",\"cityId\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"))
                .andExpect(jsonPath("$.errors.cityId").value("Cidade inválida."));
        mvc.perform(put("/api/registrations/calendars/5")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{nope"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_JSON"));
    }

    @Test
    void businessErrorAnswers422WithTheMessage() throws Exception {
        when(calendarsService.update(anyInt(), any(), any())).thenThrow(new BusinessException("Escolha a cidade."));
        mvc.perform(put("/api/registrations/calendars/5")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"X\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Escolha a cidade."));
    }

    @Test
    void companyOutsideTheUserScopeIsRefused() throws Exception {
        // with real credentials the filter would refuse ?companyId=2 for a user of company 1; the rule itself:
        CredentialsDTO restricted =
                (CredentialsDTO) as(Set.of(), false, List.of(1)).getPrincipal();
        org.junit.jupiter.api.Assertions.assertFalse(restricted.canReachCompany(2));
        org.junit.jupiter.api.Assertions.assertTrue(restricted.canReachCompany(1));
    }

    @Test
    void unknownApiPathNeedsCredentialsAndPreflightIsAnswered() throws Exception {
        // an unknown /api path is covered by the security chain: no credentials, the same 401 of every route
        mvc.perform(get("/api/nothingHere"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
        // the preflight is answered by the CORS of Spring Security (ApiCors)
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options(
                                "/api/registrations/calendars")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}

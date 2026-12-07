package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.nr1.Nr1CompaniesDTO;
import com.projecterp.ponto.dtos.nr1.Nr1CompanyDTO;
import com.projecterp.ponto.dtos.nr1.Nr1KeyChangeDTO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.nr1.Nr1KeyService;
import com.projecterp.ponto.services.nr1.Nr1PanelService;
import com.projecterp.ponto.services.nr1.Nr1ReadingService;
import com.projecterp.ponto.services.nr1.Nr1SettingsService;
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

/* NR-1 on Spring MVC + Security, services mocked (no database). */
@SpringBootTest
@AutoConfigureMockMvc
class Nr1WebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    Nr1SettingsService settingsService;

    @MockitoBean
    Nr1KeyService keyService;

    @MockitoBean
    Nr1ReadingService readingService;

    @MockitoBean
    Nr1PanelService panelService;

    private static Authentication as(Set<String> roles, boolean master, boolean device) {
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                null,
                master,
                device,
                null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication user() {
        return as(Roles.forPanelUser(false, false), false, false);
    }

    private static Authentication master() {
        return as(Roles.forPanelUser(true, true), true, false);
    }

    @Test
    void companiesInTheNewContract() throws Exception {
        when(settingsService.companies(any()))
                .thenReturn(
                        new Nr1CompaniesDTO(false, List.of(new Nr1CompanyDTO(3, "ACME", true, "LGPD", null, "admin"))));
        mvc.perform(get("/api/nr1/companies").with(authentication(user())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canChange").value(false))
                .andExpect(jsonPath("$.items[0].name").value("ACME"))
                .andExpect(jsonPath("$.items[0].legalBasis").value("LGPD"));
    }

    @Test
    void keysAreForTheMasterOnly() throws Exception {
        mvc.perform(get("/api/nr1/keys").with(authentication(user())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        when(keyService.tenants(any())).thenReturn(List.of());
        mvc.perform(get("/api/nr1/keys").with(authentication(master()))).andExpect(status().isOk());
        when(keyService.save(any(), any(), any(), any())).thenReturn(new Nr1KeyChangeDTO(2, "ok"));
        mvc.perform(put("/api/nr1/keys/acme/all")
                        .with(authentication(master()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false,\"responsibleName\":\"Maria Silva\",\"responsibleCpf\":\"1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companies").value(2));
    }

    @Test
    void monitorValidatesThePeriodAndRefusesDevices() throws Exception {
        mvc.perform(get("/api/nr1/data?from=2026-11-01").with(authentication(master())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
        when(panelService.monitor(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new ForbiddenException("só o master", "FORBIDDEN"));
        mvc.perform(get("/api/nr1/data?from=2026-11-01&to=2026-11-10").with(authentication(user())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("só o master"));
        mvc.perform(get("/api/nr1/companies").with(authentication(as(Roles.forDevice(false), false, true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }
}

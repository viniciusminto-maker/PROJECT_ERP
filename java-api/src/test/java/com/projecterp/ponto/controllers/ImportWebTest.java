package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.imports.ImportDefaultsDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO;
import com.projecterp.ponto.dtos.imports.SaturnoDatabaseDTO;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.AdminPort;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.imports.ImportService;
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
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/* The Saturno import routes in the whole Spring context without a database: master only, admin port only. */
@SpringBootTest
@AutoConfigureMockMvc
class ImportWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ImportService importService;

    private static Authentication as(boolean master) {
        Set<String> roles = Roles.forPanelUser(master, false);
        CredentialsDTO c = new CredentialsDTO(
                1L,
                1L,
                "admin",
                "acme",
                "project_erp_new",
                null,
                master,
                false,
                null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static RequestPostProcessor adminPort() {
        return r -> {
            r.setLocalPort(AdminPort.port());
            return r;
        };
    }

    @Test
    void masterListsTheSources() throws Exception {
        when(importService.sources("srv,1433")).thenReturn(List.of(new SaturnoDatabaseDTO("SATURNO", 120, 42)));
        mvc.perform(get("/api/admin/import/sources")
                        .param("server", "srv,1433")
                        .with(adminPort())
                        .with(authentication(as(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("SATURNO"))
                .andExpect(jsonPath("$[0].tableCount").value(120))
                .andExpect(jsonPath("$[0].employeeCount").value(42));
    }

    @Test
    void invalidServerIs400() throws Exception {
        mvc.perform(get("/api/admin/import/sources")
                        .param("server", "x;Trusted_Connection=yes")
                        .with(adminPort())
                        .with(authentication(as(true))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }

    @Test
    void nonMasterIsRefused() throws Exception {
        mvc.perform(get("/api/admin/import/sources").with(adminPort()).with(authentication(as(false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void publicPortDoesNotHaveTheRoute() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(AdminPort.port() > 0 && AdminPort.port() != 80);
        mvc.perform(get("/api/admin/import/sources").with(authentication(as(true))))
                .andExpect(status().isNotFound());
    }

    @Test
    void defaultsAndUnknownTenant() throws Exception {
        when(importService.defaults("empresa2"))
                .thenReturn(new ImportDefaultsDTO(
                        List.of(new ImportDefaultsDTO.Option(1, "PADRAO")),
                        List.of(new ImportDefaultsDTO.Option(2, "COMERCIAL"))));
        when(importService.defaults("nope")).thenThrow(new NotFoundException("Base não encontrada."));
        mvc.perform(get("/api/admin/import/empresa2/defaults").with(adminPort()).with(authentication(as(true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parameters[0].code").value(1))
                .andExpect(jsonPath("$.schedules[0].description").value("COMERCIAL"));
        mvc.perform(get("/api/admin/import/nope/defaults").with(adminPort()).with(authentication(as(true))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Base não encontrada."));
    }

    @Test
    void registrationValidatesTheOriginAndAnswersTheCounts() throws Exception {
        mvc.perform(post("/api/admin/import/registration")
                        .with(adminPort())
                        .with(authentication(as(true)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\":\"x y\",\"tenant\":\"empresa2\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.origin").value("Escolha o banco do Saturno (origem)."));
        var count = new RegistrationImportResultDTO.Count(1, 2);
        when(importService.importRegistration(any(), any()))
                .thenReturn(new RegistrationImportResultDTO(
                        true,
                        count,
                        count,
                        count,
                        count,
                        count,
                        new RegistrationImportResultDTO.Employees(3, 1, List.of("ANA (crachá 1): crachá já existe"))));
        mvc.perform(post("/api/admin/import/registration")
                        .with(adminPort())
                        .with(authentication(as(true)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\":\"SATURNO\",\"tenant\":\"empresa2\",\"parameterCode\":1,"
                                + "\"scheduleCode\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulated").value(true))
                .andExpect(jsonPath("$.companies.created").value(1))
                .andExpect(jsonPath("$.employees.imported").value(3))
                .andExpect(jsonPath("$.employees.reasons[0]").value("ANA (crachá 1): crachá já existe"));
    }

    @Test
    void secondImportAtTheSameTimeIs409() throws Exception {
        when(importService.importRegistration(any(), any()))
                .thenThrow(
                        new ConflictException("Já existe uma importação rodando. Aguarde terminar.", "IMPORT_RUNNING"));
        mvc.perform(post("/api/admin/import/registration")
                        .with(adminPort())
                        .with(authentication(as(true)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\":\"SATURNO\",\"tenant\":\"empresa2\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IMPORT_RUNNING"));
    }
}

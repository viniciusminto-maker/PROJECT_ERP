package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.calculation.TimeCardPdfDTO;
import com.projecterp.ponto.dtos.closure.ClosureCompaniesDTO;
import com.projecterp.ponto.dtos.closure.SkipDTO;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.calculation.TimeCalculationService;
import com.projecterp.ponto.services.closure.ClosureJobsService;
import com.projecterp.ponto.services.closure.ClosureService;
import com.projecterp.ponto.utils.Roles;
import java.time.LocalDate;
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

/* The closure and time-calculation routes in the whole Spring context without a database (services mocked). */
@SpringBootTest
@AutoConfigureMockMvc
class ClosureWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ClosureService closureService;

    @MockitoBean
    ClosureJobsService jobsService;

    @MockitoBean
    TimeCalculationService timeCalculationService;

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
                device ? 4L : null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false);
    }

    @Test
    void withoutCredentials401() throws Exception {
        mvc.perform(get("/api/closure/companies")).andExpect(status().isUnauthorized());
    }

    @Test
    void companiesInEnglish() throws Exception {
        when(jobsService.companies(any()))
                .thenReturn(new ClosureCompaniesDTO(true, LocalDate.of(2026, 11, 23), List.of()));
        mvc.perform(get("/api/closure/companies").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.engineAvailable").value(true))
                .andExpect(jsonPath("$.today").value("2026-11-23"));
    }

    @Test
    void deviceCannotReachTheClosure() throws Exception {
        mvc.perform(get("/api/closure/companies").with(authentication(as(Roles.forDevice(false), true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void settleIsRefusedWith422() throws Exception {
        mvc.perform(post("/api/closure/settle").with(authentication(panelUser())))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value(ClosureService.SETTLE_MOVED));
    }

    @Test
    void skippedDaysAnswer409WithTheDetails() throws Exception {
        when(jobsService.changePeriod(any(), any()))
                .thenThrow(new ConflictException(
                        "confirme",
                        "SKIP_NOT_CONFIRMED",
                        new SkipDTO(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 10), 10)));
        mvc.perform(post("/api/closure/period")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"companyId\":3,\"start\":\"2026-10-11\",\"end\":\"2026-11-10\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SKIP_NOT_CONFIRMED"))
                .andExpect(jsonPath("$.details.days").value(10))
                .andExpect(jsonPath("$.details.from").value("2026-10-01"));
    }

    @Test
    void bodyWithoutCompanyIs400() throws Exception {
        mvc.perform(post("/api/closure/undoSettlement")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.companyId").value("Informe a empresa."));
    }

    @Test
    void unknownJobIs404() throws Exception {
        when(jobsService.job(eq("x"), any())).thenThrow(new NotFoundException("Processamento não encontrado."));
        mvc.perform(get("/api/closure/job/x").with(authentication(panelUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void deviceReachesTheTimeCalculation() throws Exception {
        when(timeCalculationService.timeCardPdf(anyInt(), anyInt(), any()))
                .thenReturn(new TimeCardPdfDTO("Espelho.pdf", "JVBERg=="));
        mvc.perform(get("/api/app/timeCalculation/pdf?employeeId=5")
                        .with(authentication(as(Roles.forDevice(false), true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("Espelho.pdf"));
        mvc.perform(get("/api/app/timeCalculation?employeeId=0").with(authentication(panelUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }
}

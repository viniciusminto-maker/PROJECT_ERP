package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.reports.PayrollExportDTO;
import com.projecterp.ponto.dtos.reports.ReportFiltersDTO;
import com.projecterp.ponto.dtos.routines.JobDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.reports.PayrollExportService;
import com.projecterp.ponto.services.reports.ReportsService;
import com.projecterp.ponto.services.routines.AfdImportService;
import com.projecterp.ponto.services.routines.AllowanceSchedulesService;
import com.projecterp.ponto.services.routines.CleanupService;
import com.projecterp.ponto.services.routines.DailyPointService;
import com.projecterp.ponto.services.routines.RecalculationService;
import com.projecterp.ponto.services.routines.RoutineJobsService;
import com.projecterp.ponto.utils.Roles;
import java.nio.charset.StandardCharsets;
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

/* Routines and reports through the whole Spring context (no database): security, validation and the error format. */
@SpringBootTest
@AutoConfigureMockMvc
class RoutinesReportsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    RoutineJobsService jobs;

    @MockitoBean
    RecalculationService recalculation;

    @MockitoBean
    AfdImportService afd;

    @MockitoBean
    CleanupService cleanup;

    @MockitoBean
    DailyPointService daily;

    @MockitoBean
    AllowanceSchedulesService allowanceSchedules;

    @MockitoBean
    PayrollExportService payroll;

    @MockitoBean
    ReportsService reports;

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

    @Test
    void withoutCredentials401AndDeviceRefused() throws Exception {
        mvc.perform(get("/api/reports/filters")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/routines/daily").with(authentication(as(Roles.forDevice(false), true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void filtersAnswerTheDto() throws Exception {
        when(reports.filters(any()))
                .thenReturn(new ReportFiltersDTO(
                        List.of(new ReportFiltersDTO.Company(1, 10, "EMPRESA", null, null)),
                        List.of(),
                        List.of(),
                        List.of()));
        mvc.perform(get("/api/reports/filters").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companies[0].description").value("EMPRESA"))
                .andExpect(jsonPath("$.companies[0].code").value(10));
    }

    @Test
    void jobNotFoundIs404() throws Exception {
        when(jobs.find(any(), any())).thenThrow(new NotFoundException("Rotina não encontrada."));
        mvc.perform(get("/api/routines/job/abc").with(authentication(panelUser())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        org.mockito.Mockito.doReturn(new JobDTO(
                        "abc",
                        "recalculation",
                        3,
                        1,
                        List.of(),
                        com.projecterp.ponto.enums.JobStatus.RUNNING,
                        "…",
                        1L))
                .when(jobs)
                .find(any(), any());
        mvc.perform(get("/api/routines/job/abc").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(1))
                .andExpect(jsonPath("$.status").value("running"));
    }

    @Test
    void businessAndForbiddenErrors() throws Exception {
        when(reports.timeCard(any(), any())).thenThrow(new BusinessException("Informe a data inicial e a final."));
        mvc.perform(post("/api/reports/timeCard")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Informe a data inicial e a final."));
        when(cleanup.clean(any(), any()))
                .thenThrow(new ForbiddenException("Somente o usuário master pode apagar dias.", "FORBIDDEN"));
        mvc.perform(post("/api/routines/cleanup")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"days\",\"until\":\"2026-01-31\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Somente o usuário master pode apagar dias."));
        mvc.perform(post("/api/routines/cleanup")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"dias\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }

    @Test
    void payrollFileComesAsAttachment() throws Exception {
        when(payroll.file(any(), any()))
                .thenReturn(new PayrollExportDTO.File(
                        "folha_2026-01-15.csv",
                        "text/csv; charset=windows-1252",
                        "FOLHA;CRACHA\r\n".getBytes(StandardCharsets.US_ASCII)));
        mvc.perform(post("/api/routines/payroll")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"referenceDate\":\"2026-01-15\",\"format\":\"csv\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"folha_2026-01-15.csv\""))
                .andExpect(content().bytes("FOLHA;CRACHA\r\n".getBytes(StandardCharsets.US_ASCII)));
        mvc.perform(post("/api/routines/payroll")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"format\":\"pdf\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.format").value("Formato inválido."));
    }

    @Test
    void maintenanceRoutesAreTheMaintenanceControllers() throws Exception {
        // /api/routines/maintenance is another module (MaintenanceController), not a route of the routines controller
        mvc.perform(get("/api/routines/maintenance/options"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
    }
}

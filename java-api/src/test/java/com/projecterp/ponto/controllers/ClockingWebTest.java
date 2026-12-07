package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.clocking.MirrorDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesResultDTO;
import com.projecterp.ponto.dtos.fiscal.CertificateDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.clocking.ClockingService;
import com.projecterp.ponto.services.clocking.FaceRecognitionService;
import com.projecterp.ponto.services.clocking.MirrorService;
import com.projecterp.ponto.services.clocking.PunchReceiptService;
import com.projecterp.ponto.services.fiscal.FiscalService;
import com.projecterp.ponto.utils.Roles;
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

/* Clocking and fiscal routes in the whole Spring context without a database: roles, device routes, errors. */
@SpringBootTest
@AutoConfigureMockMvc
class ClockingWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    ClockingService clockingService;

    @MockitoBean
    FaceRecognitionService faceRecognitionService;

    @MockitoBean
    MirrorService mirrorService;

    @MockitoBean
    PunchReceiptService punchReceiptService;

    @MockitoBean
    FiscalService fiscalService;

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
    void deviceReadsTheMirrorOfTheDay() throws Exception {
        when(mirrorService.day(anyInt(), any(), any()))
                .thenReturn(new MirrorDTO.DayDetail(
                        LocalDate.of(2026, 11, 20),
                        List.of(),
                        List.of(),
                        new MirrorDTO.Hours(0, 0, 0, 480d, -480),
                        false,
                        MirrorDTO.Planned.EMPTY,
                        List.of()));
        mvc.perform(get("/api/clocking/day?employeeId=5&date=2026-11-20").with(authentication(device())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2026-11-20"))
                .andExpect(jsonPath("$.totals.baseMinutes").value(480));
    }

    @Test
    void deviceCannotPunchOnTheWebClock() throws Exception {
        mvc.perform(post("/api/clocking/register")
                        .with(authentication(device()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":5}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void registerWithoutEmployeeAnswers400() throws Exception {
        mvc.perform(post("/api/clocking/register")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.employeeId").value("Colaborador obrigatório."))
                .andExpect(jsonPath("$.details.fields[0].field").value("employeeId"))
                .andExpect(jsonPath("$.details.fields[0].code").value("REQUIRED"));
    }

    @Test
    void dayWithoutDateAnswers400() throws Exception {
        mvc.perform(get("/api/clocking/day?employeeId=5").with(authentication(panelUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"))
                .andExpect(jsonPath("$.details.fields[0].field").value("date"))
                .andExpect(jsonPath("$.details.fields[0].code").value("REQUIRED"));
        mvc.perform(get("/api/clocking/days?employeeId=0").with(authentication(panelUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.employeeId").value("Colaborador obrigatório."))
                .andExpect(jsonPath("$.details.fields[0].field").value("employeeId"))
                .andExpect(jsonPath("$.details.fields[0].code").value("RANGE"));
    }

    @Test
    void deviceSendsItsQueue() throws Exception {
        when(clockingService.syncPunches(any(), any()))
                .thenReturn(new SyncPunchesResultDTO(Map.of("a", "000000001"), List.of(), Map.of(), Map.of()));
        mvc.perform(post("/api/sync/punches")
                        .with(authentication(device()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"punches\":[{\"localId\":\"a\",\"employeeId\":5}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted.a").value("000000001"));
    }

    @Test
    void deviceCannotReadTheFiscalFiles() throws Exception {
        mvc.perform(get("/api/fiscal/certificate").with(authentication(device())))
                .andExpect(status().isForbidden());
        when(fiscalService.certificate()).thenReturn(new CertificateDTO(false, null, null, null));
        mvc.perform(get("/api/fiscal/certificate").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.configured").value(false));
    }

    @Test
    void fiscalRuleAnswers422() throws Exception {
        when(fiscalService.afd(any(), any())).thenThrow(new BusinessException("Escolha a empresa."));
        mvc.perform(post("/api/fiscal/afd")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serial\":\"123\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Escolha a empresa."));
    }
}

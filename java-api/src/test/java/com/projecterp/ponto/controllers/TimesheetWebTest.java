package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.solicitations.SolicitationCreatedDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationPhotoDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.solicitations.SolicitationsService;
import com.projecterp.ponto.services.timesheet.CollectiveTimesheetService;
import com.projecterp.ponto.services.timesheet.TimesheetGridViewService;
import com.projecterp.ponto.services.timesheet.TimesheetService;
import com.projecterp.ponto.services.timesheet.TimesheetSuggestionService;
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
 * Timesheet, collective timesheet and solicitations in the whole Spring context without a database: roles, the device
 * routes, the new paths (camelCase, path values in English) and the error contract.
 */
@SpringBootTest
@AutoConfigureMockMvc
class TimesheetWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    TimesheetService timesheetService;

    @MockitoBean
    TimesheetGridViewService gridViewService;

    @MockitoBean
    TimesheetSuggestionService suggestionService;

    @MockitoBean
    CollectiveTimesheetService collectiveService;

    @MockitoBean
    SolicitationsService solicitationsService;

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
                Set.of(5L),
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
        mvc.perform(get("/api/timesheet/options")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/solicitations")).andExpect(status().isUnauthorized());
    }

    @Test
    void deviceDoesNotReachTheTimesheetNorTheHrQueue() throws Exception {
        mvc.perform(get("/api/timesheet/grid").with(authentication(device())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
        mvc.perform(get("/api/solicitations").with(authentication(device()))).andExpect(status().isForbidden());
    }

    @Test
    void deviceAsksThroughTheAppRoutes() throws Exception {
        when(solicitationsService.request(any(), any(), any()))
                .thenReturn(new SolicitationCreatedDTO(42, SolicitationsService.SENT));
        mvc.perform(post("/api/app/solicitations")
                        .with(authentication(device()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":5,\"type\":\"MISSING_PUNCH\",\"day\":\"2026-10-29\","
                                + "\"hours\":[\"12:34\"],\"reason\":\"esqueci\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.message").value(SolicitationsService.SENT));
        when(solicitationsService.request(any(), any(), any()))
                .thenThrow(
                        new ConflictException("Já existe um pedido igual para esse dia esperando o RH.", "DUPLICATED"));
        mvc.perform(post("/api/app/solicitations")
                        .with(authentication(device()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":5}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATED"));
    }

    @Test
    void punchActionUsesTheEnglishPathValues() throws Exception {
        when(timesheetService.changePunch(anyLong(), eq("disregard"), any(), any()))
                .thenReturn(new TimesheetResultDTO("Batida desconsiderada.", true, null));
        mvc.perform(post("/api/timesheet/punches/9/disregard")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"justificationId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Batida desconsiderada."))
                .andExpect(jsonPath("$.recalculated").value(true));
        // the old Portuguese value is not a route of the new contract
        mvc.perform(post("/api/timesheet/punches/9/desconsiderar")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void businessRuleIs422AndBadDateIs400() throws Exception {
        when(timesheetService.changeDays(eq("schedule"), any(), any()))
                .thenThrow(new BusinessException("Escolha um horário válido."));
        mvc.perform(post("/api/timesheet/days/schedule")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":5,\"dates\":[\"2026-10-20\"],\"value\":99}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message").value("Escolha um horário válido."));
        mvc.perform(get("/api/timesheet/grid?employeeId=5&start=20/10/2026").with(authentication(panelUser())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gridAndOnCallReadTheNewParameters() throws Exception {
        mvc.perform(get("/api/timesheet/grid?employeeId=5&start=2026-10-01&end=2026-10-31&showDisregarded=true")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk());
        verify(gridViewService)
                .grid(
                        eq(5),
                        eq(java.time.LocalDate.of(2026, 10, 1)),
                        eq(java.time.LocalDate.of(2026, 10, 31)),
                        eq(true),
                        any());
        when(timesheetService.standbyList(any(), any(), any(), any())).thenReturn(List.of());
        mvc.perform(get("/api/timesheet/onCall?employeeId=5&start=2026-10-01&end=2026-10-31")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        mvc.perform(get("/api/timesheet/suggestions?employeeId=5&simulate=false")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk());
        verify(suggestionService).suggestions(eq(5), any(), any(), eq(false), any());
    }

    @Test
    void collectiveAndThePhoto() throws Exception {
        when(collectiveService.pending(any(), any())).thenReturn(List.of());
        mvc.perform(post("/api/timesheet/collective/pending")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"start\":\"2026-10-01\",\"end\":\"2026-10-31\",\"types\":{\"late\":false}}"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        when(solicitationsService.photo(anyLong(), any()))
                .thenReturn(new SolicitationPhotoDTO(new byte[] {(byte) 0xFF, (byte) 0xD8, 1}, "image/jpeg"));
        mvc.perform(get("/api/solicitations/10/photo").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", "no-store, private"));
    }
}

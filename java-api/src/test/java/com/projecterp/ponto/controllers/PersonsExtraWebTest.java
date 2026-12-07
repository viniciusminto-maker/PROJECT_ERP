package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyDTO;
import com.projecterp.ponto.dtos.maintenance.MaintenanceApplyResultDTO;
import com.projecterp.ponto.dtos.personsextra.ToleranceDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayConfirmationDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdayPreviewDTO;
import com.projecterp.ponto.enums.ToleranceType;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.maintenance.MaintenanceService;
import com.projecterp.ponto.services.personsextra.RostersService;
import com.projecterp.ponto.services.personsextra.SituationsService;
import com.projecterp.ponto.services.personsextra.TolerancesService;
import com.projecterp.ponto.services.personsextra.WorkdayService;
import com.projecterp.ponto.utils.Roles;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/*
 * Persons extra (workday, situations, tolerances, rosters) and the general maintenance in the whole Spring context
 * WITHOUT a database: routes, roles, validation and the error body. Services mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PersonsExtraWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    WorkdayService workdayService;

    @MockitoBean
    SituationsService situationsService;

    @MockitoBean
    TolerancesService tolerancesService;

    @MockitoBean
    RostersService rostersService;

    @MockitoBean
    MaintenanceService maintenanceService;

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
        mvc.perform(get("/api/persons/5/workday")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/routines/maintenance/history").with(authentication(as(Roles.forDevice(false), true))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void workdayAdjustmentsAnswer409WithThePreview() throws Exception {
        when(workdayService.save(eq(5), isNull(), any(), any()))
                .thenThrow(new ApiErrorException(
                        HttpStatus.CONFLICT,
                        "Confira os ajustes no histórico antes de gravar.",
                        "CONFIRMATION_REQUIRED",
                        new WorkdayConfirmationDTO(
                                List.of("Dividida: ..."),
                                List.of(new WorkdayPreviewDTO("H", "NOITE", "2026-03-01", null, true)))));
        mvc.perform(post("/api/persons/5/workday")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"H\",\"scheduleId\":20,\"start\":\"2026-03-01\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONFIRMATION_REQUIRED"))
                .andExpect(jsonPath("$.details.alerts[0]").value("Dividida: ..."))
                .andExpect(jsonPath("$.details.preview[0].isNew").value(true));
    }

    @Test
    void deleteValidityReadsConfirm() throws Exception {
        mvc.perform(delete("/api/persons/5/workday/9?confirm=true").with(authentication(panelUser())))
                .andExpect(status().isOk());
        verify(workdayService).delete(eq(5), eq(9), eq(true), any());
    }

    @Test
    void tolerancesUseTheEnglishPathAndValidateTheMinutes() throws Exception {
        when(tolerancesService.list(ToleranceType.LATE))
                .thenReturn(List.of(new ToleranceDTO(1, 1, "10 MIN", 10, true, null, false, null, false, 10, false)));
        mvc.perform(get("/api/registrations/tolerances/late").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].entryMinutes").value(10))
                .andExpect(jsonPath("$[0].entryDeduct").value(true));
        mvc.perform(post("/api/registrations/tolerances/overtime")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":1,\"description\":\"X\",\"entryMinutes\":300}"))
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.errors.entryMinutes").value("As tolerâncias devem ficar entre 0 e 240 minutos."));
    }

    @Test
    void rosterCreateAnswers201() throws Exception {
        when(rostersService.create(any(), any())).thenReturn(new SaveResultDTO(4, "Escala cadastrada com sucesso."));
        mvc.perform(post("/api/registrations/rosters")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":1,\"description\":\"12X36\",\"start\":\"2026-01-01\",\"days\":"
                                + "[{\"type\":\"T\",\"scheduleId\":1},{\"type\":\"F\"}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void maintenanceWithoutPersonsIs400AndTheValueAcceptsNumbersAndBooleans() throws Exception {
        mvc.perform(post("/api/routines/maintenance/apply")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"option\":11,\"personIds\":[],\"value\":\"1\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.personIds").value("Marque pelo menos um colaborador."));
        when(maintenanceService.apply(any(), any()))
                .thenReturn(new MaintenanceApplyResultDTO(3, 1, List.of(), List.of(), "ok"));
        ArgumentCaptor<MaintenanceApplyDTO> body = ArgumentCaptor.forClass(MaintenanceApplyDTO.class);
        mvc.perform(post("/api/routines/maintenance/apply")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"option\":16,\"personIds\":[5],\"value\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sequence").value(3));
        mvc.perform(post("/api/routines/maintenance/apply")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"option\":11,\"personIds\":[5],\"value\":1}"))
                .andExpect(status().isOk());
        verify(maintenanceService, org.mockito.Mockito.times(2)).apply(body.capture(), any());
        org.junit.jupiter.api.Assertions.assertEquals(
                "true", body.getAllValues().get(0).value());
        org.junit.jupiter.api.Assertions.assertEquals(
                "1", body.getAllValues().get(1).value());
    }

    @Test
    void maintenancePersonsValidatesTheStatus() throws Exception {
        mvc.perform(get("/api/routines/maintenance/persons?status=todos").with(authentication(panelUser())))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/routines/maintenance/persons?status=all&companyId=2")
                        .with(authentication(panelUser())))
                .andExpect(status().isOk());
        verify(maintenanceService).people(any(), any());
    }

    @Test
    void undoRoute() throws Exception {
        mvc.perform(post("/api/routines/maintenance/undo/12").with(authentication(panelUser())))
                .andExpect(status().isOk());
        verify(maintenanceService).undo(eq(12), any());
        verify(situationsService, org.mockito.Mockito.never()).delete(anyInt(), anyInt(), any());
    }
}

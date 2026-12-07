package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.persons.CpfPersonDTO;
import com.projecterp.ponto.dtos.persons.DeviceLoginDTO;
import com.projecterp.ponto.dtos.persons.JustificationDTO;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.dtos.persons.PersonPageDTO;
import com.projecterp.ponto.dtos.persons.PersonPhotoDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveResultDTO;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.persons.DeviceAccessService;
import com.projecterp.ponto.services.persons.LookupsService;
import com.projecterp.ponto.services.persons.PersonFacesService;
import com.projecterp.ponto.services.persons.PersonsService;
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

/*
 * The persons routes in the whole Spring context without a database: roles, device split, contract fields and the
 * error format. Services are mocked; the credentials are set as the authentication filter would.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PersonsWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    PersonsService personsService;

    @MockitoBean
    PersonFacesService facesService;

    @MockitoBean
    LookupsService lookupsService;

    @MockitoBean
    DeviceAccessService deviceAccessService;

    private static Authentication as(Set<String> roles, boolean device) {
        CredentialsDTO c = new CredentialsDTO(
                device ? null : 1L,
                1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                null,
                false,
                device,
                device ? 3L : null,
                device ? null : Set.of(),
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
    void listAnswersTheEnglishContract() throws Exception {
        when(personsService.list(any(), any()))
                .thenReturn(new PersonPageDTO(
                        1,
                        30,
                        1,
                        1,
                        List.of(new PersonListItemDTO(
                                7,
                                1001L,
                                "1001",
                                "MARIA",
                                "12345678909",
                                "EMPRESA",
                                "RH",
                                "ANALISTA",
                                LocalDate.of(2026, 2, 1),
                                false,
                                null,
                                true,
                                false))));
        mvc.perform(get("/api/persons?status=active&face=with").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].id").value(7))
                .andExpect(jsonPath("$.items[0].badge").value(1001))
                .andExpect(jsonPath("$.items[0].admissionDate").value("2026-02-01"))
                .andExpect(jsonPath("$.items[0].hasPhoto").value(true));
    }

    @Test
    void oldStatusValueIsInvalid() throws Exception {
        mvc.perform(get("/api/persons?status=todos").with(authentication(panelUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }

    @Test
    void deviceCannotReachThePanelRoutes() throws Exception {
        mvc.perform(get("/api/persons").with(authentication(device())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void createAnswers201AndConflictAnswers409WithTheSuggestion() throws Exception {
        when(personsService.create(any(), any())).thenReturn(new PersonSaveResultDTO(9, null));
        mvc.perform(post("/api/persons")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MARIA\",\"badge\":\"1001\",\"admissionDate\":\"2026-02-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9));
        when(personsService.update(eq(9), any(), any()))
                .thenThrow(new ConflictException(
                        "Este CPF já está cadastrado em: X.",
                        "DUPLICATED",
                        Map.of("field", "dualLink", "suggestion", 2)));
        mvc.perform(put("/api/persons/9")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MARIA\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATED"))
                .andExpect(jsonPath("$.details.suggestion").value(2));
    }

    @Test
    void personOutsideTheCompaniesIs403() throws Exception {
        when(personsService.detail(eq(5), any()))
                .thenThrow(new ForbiddenException(
                        "Seu usuário não tem acesso a este colaborador (é de outra empresa).", "COMPANY_FORBIDDEN"));
        mvc.perform(get("/api/persons/5").with(authentication(panelUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COMPANY_FORBIDDEN"));
    }

    @Test
    void imageIsBinaryWithPrivateCache() throws Exception {
        when(facesService.image(eq(7), anyString(), any(), any()))
                .thenReturn(new PersonPhotoDTO(new byte[] {1, 2, 3}, "image/png"));
        mvc.perform(get("/api/persons/7/image?format=png&w=76").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "private, max-age=300"));
    }

    @Test
    void justificationsUseTheEnglishPathValues() throws Exception {
        when(lookupsService.justifications("punch")).thenReturn(List.of(new JustificationDTO(1, 1, "ESQUECEU")));
        mvc.perform(get("/api/justifications/punch").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("ESQUECEU"));
    }

    @Test
    void deviceRoutes() throws Exception {
        when(deviceAccessService.deviceLogins(any())).thenReturn(List.of(new DeviceLoginDTO("rh")));
        mvc.perform(get("/api/sync/admins").with(authentication(device())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].login").value("rh"));
        when(deviceAccessService.byCpf(anyString(), any()))
                .thenReturn(new CpfPersonDTO("cpf:h", "MARIA", "h", List.of()));
        mvc.perform(post("/api/app/cpf")
                        .with(authentication(device()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cpf\":\"123.456.789-09\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cpfHash").value("h"));
    }

    @Test
    void panelUserCannotListTheDeviceLogins() throws Exception {
        mvc.perform(get("/api/sync/admins").with(authentication(panelUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void deviceCannotIssueTheFaceGrant() throws Exception {
        mvc.perform(post("/api/app/faces/authorization").with(authentication(device())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
    }

    @Test
    void lookupCreateAnswers201() throws Exception {
        when(lookupsService.create(anyString(), any(), any())).thenReturn(null);
        mvc.perform(post("/api/lookups/departments")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":10,\"description\":\"RH\"}"))
                .andExpect(status().isCreated());
    }
}

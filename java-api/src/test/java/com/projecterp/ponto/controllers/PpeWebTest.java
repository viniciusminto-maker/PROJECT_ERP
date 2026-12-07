package com.projecterp.ponto.controllers;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.ppe.AppEmployeeDTO;
import com.projecterp.ponto.dtos.ppe.AppHomeDTO;
import com.projecterp.ponto.dtos.ppe.FileDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MaterialSaveDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreatedDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.ppe.CaepiService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.ppe.PpeMovementService;
import com.projecterp.ponto.services.ppe.PpeQueryService;
import com.projecterp.ponto.services.ppe.PpeReportService;
import com.projecterp.ponto.services.ppe.PpeService;
import com.projecterp.ponto.utils.Roles;
import java.math.BigDecimal;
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
 * The PPE routes in the whole Spring context WITHOUT a database: security by URL (device routes) and by endpoint
 * (ROLE_PPE_*), the English contract, files as bytes with their headers and the error format. Services mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PpeWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    PpeAdminService admin;

    @MockitoBean
    PpeMovementService movements;

    @MockitoBean
    PpeQueryService queries;

    @MockitoBean
    PpeReportService reports;

    @MockitoBean
    CaepiService caepi;

    @MockitoBean
    PpeService rules;

    private static Authentication as(Set<String> roles, boolean device) {
        CredentialsDTO c = new CredentialsDTO(
                device ? null : 1L,
                1L,
                device ? "device:tablet" : "almox",
                "acme",
                "project_erp_new",
                null,
                false,
                device,
                device ? 9L : null,
                device ? null : Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false);
    }

    private static Authentication plainDevice() {
        return as(Roles.forDevice(false), true);
    }

    private static Authentication warehouseDevice() {
        return as(Roles.forDevice(true), true);
    }

    private static MaterialDTO material() {
        return new MaterialDTO(
                7,
                "LUVA01",
                "LUVA DE VAQUETA",
                com.projecterp.ponto.enums.PpeMaterialType.PPE,
                "12345",
                "2027-01-01",
                "VÁLIDO",
                null,
                null,
                90,
                new BigDecimal("12.50"),
                2,
                null,
                true,
                true,
                false,
                null,
                5,
                Map.of("1", 5),
                3,
                true,
                false,
                39L);
    }

    @Test
    void withoutCredentials401() throws Exception {
        mvc.perform(get("/api/ppe/materials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("TOKEN_MISSING"));
        mvc.perform(get("/api/app/ppe")).andExpect(status().isUnauthorized());
    }

    @Test
    void panelUserListsMaterialsInEnglish() throws Exception {
        when(admin.materials(true)).thenReturn(List.of(material()));
        mvc.perform(get("/api/ppe/materials?all=true").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("LUVA01"))
                .andExpect(jsonPath("$[0].caNumber").value("12345"))
                .andExpect(jsonPath("$[0].unitPrice").value(12.5))
                .andExpect(jsonPath("$[0].stockByWarehouse.1").value(5))
                .andExpect(jsonPath("$[0].caDaysLeft").value(39))
                // the material type keeps the stored code on the wire (docs/contrato/ppe.md)
                .andExpect(jsonPath("$[0].type").value("EPI"));
    }

    @Test
    void materialTypeAcceptsTheCodesTheClientsSendAndTheEnglishNames() throws Exception {
        String[][] cases = {
            {"UNIFORME", "UNIFORM"},
            {"FERRAMENTA", "TOOL"},
            {"MATERIAL", "MATERIAL"},
            {"EPI", "PPE"},
            {"TOOL", "TOOL"},
            {"QUALQUER", "PPE"}
        };
        for (String[] c : cases) {
            org.mockito.Mockito.clearInvocations(admin);
            when(admin.createMaterial(any())).thenReturn(new SaveResultDTO(7, "Material cadastrado."));
            mvc.perform(post("/api/ppe/materials")
                            .with(authentication(panelUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\":\"X\",\"description\":\"Y\",\"type\":\"" + c[0] + "\"}"))
                    .andExpect(status().isCreated());
            var body = org.mockito.ArgumentCaptor.forClass(MaterialSaveDTO.class);
            org.mockito.Mockito.verify(admin).createMaterial(body.capture());
            org.junit.jupiter.api.Assertions.assertEquals(
                    PpeMaterialType.valueOf(c[1]), body.getValue().type(), c[0]);
        }
    }

    @Test
    void deviceOnlyReachesTheAppAndTheWarehouseRoutes() throws Exception {
        // a route outside the device list: refused by URL
        mvc.perform(post("/api/ppe/stock/entry")
                        .with(authentication(warehouseDevice()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WAREHOUSE_ROUTE_FORBIDDEN"));
        // a warehouse route without the warehouse credential: refused by role
        mvc.perform(get("/api/ppe/materials").with(authentication(plainDevice())))
                .andExpect(status().isForbidden());
        // the warehouse credential reaches it
        when(admin.materials(false)).thenReturn(List.of());
        mvc.perform(get("/api/ppe/materials").with(authentication(warehouseDevice())))
                .andExpect(status().isOk());
        // the employee app: the plain device yes, the warehouse login no (as the legacy authMW)
        when(queries.appHome(eq(5), any()))
                .thenReturn(new AppHomeDTO(
                        new AppEmployeeDTO(5, "JOSE", null), false, List.of(), List.of(), List.of(), List.of()));
        mvc.perform(get("/api/app/ppe?personId=5").with(authentication(plainDevice())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employee.name").value("JOSE"));
        mvc.perform(get("/api/app/ppe?personId=5").with(authentication(warehouseDevice())))
                .andExpect(status().isForbidden());
        // terms of several movements are not a warehouse route
        mvc.perform(post("/api/ppe/movements/terms")
                        .with(authentication(warehouseDevice()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    /** the X-Almox credential reaches every legacy WAREHOUSE_ROUTES path (any method), and nothing else */
    @Test
    void warehouseCredentialReachesExactlyTheLegacyWarehouseRoutes() throws Exception {
        String[][] reached = {
            {"GET", "/api/ppe/offline"},
            {"GET", "/api/ppe/support"},
            {"GET", "/api/ppe/materials"},
            {"POST", "/api/ppe/materials"},
            {"GET", "/api/ppe/materials/7/photo"},
            {"POST", "/api/ppe/materials/7/photo"},
            {"GET", "/api/ppe/employees"},
            {"GET", "/api/ppe/employees/5"},
            {"GET", "/api/ppe/movements"},
            {"POST", "/api/ppe/movements"},
            {"GET", "/api/ppe/movements/9"},
            {"POST", "/api/ppe/movements/9/complete"},
            {"GET", "/api/ppe/movements/9/term"},
            {"POST", "/api/ppe/movements/9/cancel"},
            {"GET", "/api/ppe/inventory"},
            {"POST", "/api/ppe/inventory"}
        };
        for (String[] r : reached) {
            int status = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(
                                    org.springframework.http.HttpMethod.valueOf(r[0]), r[1])
                            .with(authentication(warehouseDevice()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andReturn()
                    .getResponse()
                    .getStatus();
            org.junit.jupiter.api.Assertions.assertNotEquals(403, status, r[0] + " " + r[1]);
            org.junit.jupiter.api.Assertions.assertNotEquals(401, status, r[0] + " " + r[1]);
        }
        String[][] refused = {
            {"GET", "/api/ppe/stock"},
            {"POST", "/api/ppe/stock/entry"},
            {"GET", "/api/ppe/materials/7"},
            {"PUT", "/api/ppe/materials/7"},
            {"POST", "/api/ppe/movements/terms"},
            {"GET", "/api/ppe/panel"},
            {"GET", "/api/app/ppe"},
            {"GET", "/api/app/ppe/manager/support"},
            {"GET", "/api/nr1/companies"},
            {"GET", "/api/registrations/calendars"},
            {"GET", "/api/clocking/day"}
        };
        for (String[] r : refused)
            mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(
                                    org.springframework.http.HttpMethod.valueOf(r[0]), r[1])
                            .with(authentication(warehouseDevice()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("WAREHOUSE_ROUTE_FORBIDDEN"));
    }

    @Test
    void createAnswers201AndTheOfflineResend200() throws Exception {
        when(movements.create(any(), any()))
                .thenReturn(
                        new MovementCreatedDTO(42, false, "Requisição criada: confirme com o rosto para concluir."));
        String body = "{\"type\":\"DELIVERY\",\"personId\":5,\"items\":[{\"materialId\":7,\"quantity\":1}]}";
        mvc.perform(post("/api/ppe/movements")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42));
        when(movements.create(any(), any())).thenReturn(new MovementCreatedDTO(42, true, "Movimento já recebido."));
        mvc.perform(post("/api/ppe/movements")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));
        // a type outside the enum: 400
        mvc.perform(post("/api/ppe/movements")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"ENTREGA\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void businessRuleAnswers422WithTheMessage() throws Exception {
        when(movements.complete(anyInt(), any(), any()))
                .thenThrow(new BusinessException("Este movimento já foi concluído ou cancelado."));
        mvc.perform(post("/api/ppe/movements/10/complete")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("BUSINESS_RULE"))
                .andExpect(jsonPath("$.message").value("Este movimento já foi concluído ou cancelado."));
    }

    @Test
    void managerModeNeedsAMaterialsManager() throws Exception {
        when(rules.asManager(any(), any()))
                .thenThrow(new ForbiddenException(
                        "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas).",
                        "PPE_MANAGER_REQUIRED"));
        mvc.perform(post("/api/app/ppe/manager/movements")
                        .with(authentication(plainDevice()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PPE_MANAGER_REQUIRED"));
    }

    @Test
    void filesKeepTheirHeaders() throws Exception {
        when(reports.report(any(), any()))
                .thenReturn(FileDTO.attachment(
                        new byte[] {'P', 'K'},
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "epi-stock-2026-11-23.xlsx"));
        mvc.perform(get("/api/ppe/report/stock?scope=all").with(authentication(panelUser())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"epi-stock-2026-11-23.xlsx\""))
                .andExpect(content().bytes(new byte[] {'P', 'K'}));
        when(admin.materialPhoto(7, true, "private, max-age=3600"))
                .thenReturn(FileDTO.cached(new byte[] {1, 2}, "image/png", "private, max-age=3600"));
        mvc.perform(get("/api/app/ppe/photo/7").with(authentication(plainDevice())))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "private, max-age=3600"));
    }
}

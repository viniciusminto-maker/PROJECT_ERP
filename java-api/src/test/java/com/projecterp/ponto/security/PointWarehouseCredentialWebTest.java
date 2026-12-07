package com.projecterp.ponto.security;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.utils.Roles;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

/*
 * The warehouse-credential rule for the point and workday group: a device holding only the X-Almox credential reaches
 * only the warehouse routes (legacy Auth.authMW, WAREHOUSE_ROUTES), so every device route of the group (sync, clocking
 * of the app, time calculation, receipt, solicitations of the app) and every panel route answer 403 "rota não
 * permitida". Refused by URL before any controller, so nothing is mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PointWarehouseCredentialWebTest {
    @Autowired
    MockMvc mvc;

    private static Authentication warehouse() {
        Set<String> roles = Roles.forDevice(true);
        CredentialsDTO c = new CredentialsDTO(
                null,
                7L,
                "almox",
                "acme",
                "project_erp_new",
                List.of(1),
                false,
                true,
                3L,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        // device routes of the group (a device without X-Almox reaches them)
        "GET, /api/sync/faces",
        "POST, /api/sync/faces",
        "POST, /api/sync/faces/sample",
        "POST, /api/sync/punches",
        "GET, /api/clocking/day?employeeId=1&date=2026-11-02",
        "GET, /api/clocking/days?employeeId=1",
        "GET, /api/clocking/period?employeeId=1",
        "GET, /api/app/timeCalculation?employeeId=1",
        "GET, /api/app/timeCalculation/pdf?employeeId=1",
        "GET, /api/app/receipt?employeeId=1",
        "GET, /api/app/solicitations?employeeId=1",
        "POST, /api/app/solicitations",
        "POST, /api/app/solicitations/5/cancel",
        // panel routes of the group (refused to every device)
        "POST, /api/clocking/recognize",
        "GET, /api/timesheet/employees",
        "GET, /api/closure/companies",
        "GET, /api/routines/daily?companyId=1&day=2026-11-02",
        "GET, /api/reports/filters",
        "GET, /api/fiscal/reps",
        "GET, /api/solicitations"
    })
    void warehouseCredentialIsRefused(String method, String path) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path)
                        .with(authentication(warehouse()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("WAREHOUSE_ROUTE_FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("rota não permitida"));
    }
}

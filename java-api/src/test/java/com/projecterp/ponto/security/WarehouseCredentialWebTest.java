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
 * A device holding only the warehouse credential (X-Almox) reaches only the warehouse routes, as in the legacy
 * Auth.authMW (WAREHOUSE_ROUTES): every route of the persons and registrations group answers 403 "rota não permitida",
 * the device routes included. The request never reaches a controller (refused by URL), so nothing is mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WarehouseCredentialWebTest {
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
        "POST, /api/app/cpf",
        "GET, /api/sync/admins",
        "POST, /api/sync/faces/registration",
        "GET, /api/app/messages?personId=1",
        "POST, /api/app/messages/5/read",
        "GET, /api/app/documents?personId=1",
        "GET, /api/app/documents/5?personId=1",
        "POST, /api/app/documents/5/sign",
        // panel routes of the group (already refused to every device)
        "GET, /api/persons",
        "GET, /api/lookups",
        "POST, /api/app/faces/authorization",
        "GET, /api/persons/1/messages",
        "GET, /api/documents",
        "GET, /api/registrations/companies",
        "GET, /api/locations/filters",
        "GET, /api/routines/maintenance/options"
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

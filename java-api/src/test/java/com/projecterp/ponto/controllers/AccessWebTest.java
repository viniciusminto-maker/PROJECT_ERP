package com.projecterp.ponto.controllers;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.dtos.auth.HealthDTO;
import com.projecterp.ponto.dtos.auth.MeDTO;
import com.projecterp.ponto.dtos.auth.SessionResponseDTO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.credential.CredentialDTO;
import com.projecterp.ponto.dtos.tenants.TenantsPageDTO;
import com.projecterp.ponto.dtos.users.UserCreatedDTO;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.auth.AuthService;
import com.projecterp.ponto.services.credential.CredentialService;
import com.projecterp.ponto.services.health.HealthService;
import com.projecterp.ponto.services.tenants.TenantsService;
import com.projecterp.ponto.services.users.UsersService;
import com.projecterp.ponto.utils.Roles;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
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

/*
 * The ACCESS group through the whole Spring context without a database: public routes, the sessions with MFA or password
 * pending, devices and warehouse credentials, master-only tenants on the admin port. Services are mocked; the credentials
 * are set as the authentication filter would.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AccessWebTest {
    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuthService authService;

    @MockitoBean
    HealthService healthService;

    @MockitoBean
    UsersService usersService;

    @MockitoBean
    CredentialService credentialService;

    @MockitoBean
    TenantsService tenantsService;

    /** the panel cookies carry an HMAC with the server key: a key of the test (never the project's mfa.chave) */
    @BeforeAll
    static void serverKey(@TempDir Path dir) throws IOException {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        Files.writeString(dir.resolve(".env"), "MFA_KEY=" + Base64.getEncoder().encodeToString(key) + "\n");
        AppConfig.load(dir);
    }

    private static Authentication as(Set<String> roles, boolean device, boolean master) {
        CredentialsDTO c = new CredentialsDTO(
                device ? null : 1L,
                device ? null : 1L,
                device ? "device:x" : "rh",
                "acme",
                "project_erp_new",
                null,
                master,
                device,
                device ? 7L : null,
                Set.of(),
                roles,
                "127.0.0.1");
        return new UsernamePasswordAuthenticationToken(
                c, null, roles.stream().map(SimpleGrantedAuthority::new).toList());
    }

    private static Authentication panelUser() {
        return as(Roles.forPanelUser(false, false), false, false);
    }

    private static RequestPostProcessor adminPort() {
        return r -> {
            r.setLocalPort(3100);
            return r;
        };
    }

    @Test
    void loginIsPublicAndThePanelGetsCookiesInsteadOfTokens() throws Exception {
        when(authService.login(any(), anyString()))
                .thenReturn(
                        new SessionResponseDTO("tk", "rf", 86_400_000L, "acme", "Acme", "rh", false, false));
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rh\",\"password\":\"x\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("tk"))
                .andExpect(jsonPath("$.companyName").value("Acme"));
        mvc.perform(post("/api/auth/login")
                        .header("X-Client", "panel")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"rh\",\"password\":\"x\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("projecterp_s=tk"))))
                .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("projecterp_r=rf"))));
    }

    @Test
    void cookieWriteWithoutTheCsrfOfTheSessionIs403() throws Exception {
        // the CSRF check comes before the session lookup: the 403 must not be overwritten by the 401 of the entry point
        mvc.perform(post("/api/auth/changePassword")
                        .header("Cookie", "projecterp_s=" + "a".repeat(96))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF"));
        mvc.perform(post("/api/auth/changePassword")
                        .header("Cookie", "projecterp_s=" + "a".repeat(96))
                        .header("X-CSRF", "f".repeat(64))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF"));
    }

    @Test
    void healthAndLogoutNeedNoCredential() throws Exception {
        when(healthService.health()).thenReturn(new HealthDTO("ok", 1L, false));
        mvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer anything"))
                .andExpect(status().isNoContent())
                .andExpect(header().stringValues("Set-Cookie", hasItem(startsWith("projecterp_s=;"))));
    }

    @Test
    void sessionWithAnExpiredPasswordOnlyChangesIt() throws Exception {
        Authentication pending = as(Roles.forPendingSession(false), false, false);
        when(authService.me(any(), anyString(), anyString()))
                .thenReturn(new MeDTO("acme", "Acme", "rh", false, false, true, null, null, false, null, null));
        mvc.perform(get("/api/auth/me").with(authentication(pending)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passwordExpired").value(true));
        when(authService.changePassword(any(), any(), anyString(), anyString())).thenReturn(new MessageDTO("ok"));
        mvc.perform(post("/api/auth/changePassword")
                        .with(authentication(pending))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"a\",\"newPassword\":\"b\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/users").with(authentication(pending)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_EXPIRED"));
        mvc.perform(get("/api/registrations/calendars").with(authentication(pending)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_EXPIRED"));
    }

    @Test
    void masterWithoutTheAuthenticatorOnlyEnrollsIt() throws Exception {
        Authentication pending = as(Roles.forPendingSession(true), false, true);
        mvc.perform(post("/api/auth/changePassword")
                        .with(authentication(pending))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));
        mvc.perform(post("/api/auth/mfa/disable")
                        .with(authentication(pending))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"));
    }

    @Test
    void credentialIsForDevicesOnly() throws Exception {
        when(credentialService.issueFor(any(), any())).thenReturn(new CredentialDTO("c", 5L, List.of(10L)));
        mvc.perform(post("/api/app/credential")
                        .with(authentication(as(Roles.forDevice(false), true, false)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"employeeId\":10,\"faceDescriptor\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credential").value("c"))
                .andExpect(jsonPath("$.employeeIds[0]").value(10));
        mvc.perform(post("/api/app/credential")
                        .with(authentication(panelUser()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/users").with(authentication(as(Roles.forDevice(false), true, false))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DEVICE_ROUTE_FORBIDDEN"));
        // the warehouse credential (X-Almox) is not a device for the device routes (as in the legacy authMW)
        mvc.perform(get("/api/auth/me").with(authentication(as(Roles.forDevice(true), true, false))))
                .andExpect(status().isForbidden());
    }

    @Test
    void usersNeedTheManageRole() throws Exception {
        mvc.perform(get("/api/users").with(authentication(panelUser())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        Authentication manager = as(Roles.forPanelUser(false, true), false, false);
        when(usersService.create(any(), any())).thenReturn(new UserCreatedDTO(9, "novo", null, true, 0));
        mvc.perform(post("/api/users")
                        .with(authentication(manager))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"novo\",\"password\":\"Ab#12345\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(9));
        mvc.perform(delete("/api/users/9").with(authentication(manager))).andExpect(status().isNoContent());
        when(usersService.reactivate(anyInt(), any())).thenReturn(new MessageDTO("ok"));
        mvc.perform(post("/api/users/9/reactivate").with(authentication(manager)))
                .andExpect(status().isOk());
    }

    @Test
    void tenantsOnlyForTheMasterOnTheAdminPort() throws Exception {
        Authentication master = as(Roles.forPanelUser(true, true), false, true);
        mvc.perform(get("/api/admin/tenants").with(authentication(master))).andExpect(status().isNotFound());
        when(tenantsService.list()).thenReturn(new TenantsPageDTO("acme", List.of()));
        mvc.perform(get("/api/admin/tenants").with(adminPort()).with(authentication(master)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateTenant").value("acme"));
        mvc.perform(get("/api/admin/tenants").with(adminPort()).with(authentication(panelUser())))
                .andExpect(status().isForbidden());
    }

    @Test
    void dashboardNeedsBothDates() throws Exception {
        mvc.perform(get("/api/dashboard/data?startDate=2026-01-01").with(authentication(panelUser())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FIELDS"));
    }
}

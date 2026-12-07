package com.projecterp.ponto.security;

import static com.projecterp.ponto.utils.Roles.ROLE_AUTH_MFA_PENDING;
import static com.projecterp.ponto.utils.Roles.ROLE_AUTH_PASSWORD_PENDING;
import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_USER;
import static com.projecterp.ponto.utils.Roles.ROLE_WAREHOUSE;

import com.projecterp.ponto.components.http.MvcAuditFilter;
import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.exceptions.ErrorResponses;
import com.projecterp.ponto.services.auth.SessionService;
import com.projecterp.ponto.services.log.ChangeLogWriter;
import jakarta.servlet.DispatcherType;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import tools.jackson.databind.json.JsonMapper;

/*
 * Spring Security of the API (ADR-004). The chain covers every /api path: the @RestController routes (all under /api) and an
 * unknown /api path (it needs credentials too, then answers 404); the web panel files do not need any. Here:
 *   - authentication by the same credentials of today (SessionAuthenticationFilter: session, cookie + X-CSRF, device);
 *   - by URL: the public routes need nothing; a session with MFA pending (master, MFA_MASTER=1) or an expired password
 *     only reaches the routes that let it finish that (PENDING_*, else 403 MFA_REQUIRED / PASSWORD_EXPIRED); a device
 *     only reaches the device routes (DEVICE_ROUTES); a device holding the warehouse credential (X-Almox, only
 *     ROLE_WAREHOUSE) only reaches the warehouse routes (WAREHOUSE_ROUTES), never the device routes, and is refused with
 *     the legacy "rota não permitida"; everything else needs a panel user (ROLE_USER);
 *   - by endpoint: @Secured with utils/Roles on every method (method security);
 *   - CORS by Spring Security with the rules of ApiCors; CSRF of the cookie and the security headers stay in the
 *     session filter and RequestEntryFilter (they also cover the panel files, outside this chain); stateless.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfiguration {

    /** routes without credentials (the session filter does not even read a token on them) */
    static final List<String> PUBLIC_ROUTES =
            List.of("/api/auth/login", "/api/auth/refresh", "/api/auth/logout", "/api/health", "/api/version");

    /** routes a device and any session (also with MFA or password pending) reach */
    static final List<String> PENDING_AND_DEVICE_ROUTES = List.of("/api/auth/me");

    /** routes a session with MFA or password pending reaches (finishes the enrollment) */
    static final List<String> PENDING_MFA_ROUTES =
            List.of("/api/auth/mfa", "/api/auth/mfa/start", "/api/auth/mfa/activate");

    /** routes a session with an expired or temporary password reaches */
    static final List<String> PENDING_PASSWORD_ROUTES = List.of("/api/auth/changePassword");

    /**
     * device routes already migrated (Spring path patterns). A device with only the warehouse credential does NOT reach
     * them: in the legacy Auth.authMW the X-Almox credential skips the device list and allows only WAREHOUSE_ROUTES.
     */
    static final List<String> DEVICE_ROUTES = List.of(
            // persons and registrations (app: CPF, admins, face registration, messages, documents)
            "/api/app/cpf",
            "/api/sync/admins",
            "/api/sync/faces/registration",
            "/api/app/messages",
            "/api/app/messages/{id}/read",
            "/api/app/documents",
            "/api/app/documents/{id}",
            "/api/app/documents/{id}/sign",
            // point and workday (clocking, sync, time calculation, receipt, solicitations of the app)
            "/api/sync/faces",
            "/api/sync/faces/sample",
            "/api/sync/punches",
            "/api/clocking/day",
            "/api/clocking/days",
            "/api/clocking/period",
            "/api/app/timeCalculation",
            "/api/app/timeCalculation/pdf",
            "/api/app/receipt",
            "/api/app/solicitations",
            "/api/app/solicitations/{id}/cancel",
            // ACCESS: employee credential and the people manager by face (PE-13)
            "/api/app/credential",
            "/api/app/persons/manager",
            "/api/app/persons/list",
            "/api/app/persons/photo",
            "/api/sync/faces/remove",
            // PPE: the employee app and the manager mode of the app (legacy ^/app/ppe(...)$ and ^/app/ppe/manager/...$)
            "/api/app/ppe",
            "/api/app/ppe/**");

    /**
     * the warehouse routes (legacy Auth.WAREHOUSE_ROUTES: ^/ppe/(offline|support|materials(/\d+/photo)?|employees(/\d+)?|
     * movements(/\d+(/(complete|term|cancel))?)?|inventory)$, any method): the only routes the X-Almox credential reaches
     */
    static final List<String> WAREHOUSE_ROUTES = List.of(
            "/api/ppe/offline",
            "/api/ppe/support",
            "/api/ppe/materials",
            "/api/ppe/materials/{id:\\d+}/photo",
            "/api/ppe/employees",
            "/api/ppe/employees/{personId:\\d+}",
            "/api/ppe/movements",
            "/api/ppe/movements/{id:\\d+}",
            "/api/ppe/movements/{id:\\d+}/{action:complete|term|cancel}",
            "/api/ppe/inventory");

    @Bean
    public SecurityFilterChain apiSecurity(
            HttpSecurity http,
            ApiProperties properties,
            SessionService sessions,
            ChangeLogWriter changeLog,
            JsonMapper json)
            throws Exception {
        RequestMatcher publicRoutes = matcher(PUBLIC_ROUTES);
        // every controller route is under /api (ControllerRoutesTest): the chain covers exactly /api and /api/**
        http.securityMatcher(matcher(List.of("/api", "/api/**")))
                .csrf(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(new ApiCors(properties.server().corsOrigins())))
                .headers(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // the async dispatch that completes a streamed answer (the Maya) was authorized by its request;
                // checking it
                // again finds no credentials, and a refusal on a committed response cuts the connection mid-stream
                .authorizeHttpRequests(a -> a.dispatcherTypeMatchers(DispatcherType.ASYNC)
                        .permitAll()
                        .requestMatchers(publicRoutes)
                        .permitAll()
                        .requestMatchers(matcher(PENDING_AND_DEVICE_ROUTES))
                        .hasAnyAuthority(ROLE_USER, ROLE_DEVICE, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING)
                        .requestMatchers(matcher(PENDING_MFA_ROUTES))
                        .hasAnyAuthority(ROLE_USER, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING)
                        .requestMatchers(matcher(PENDING_PASSWORD_ROUTES))
                        .hasAnyAuthority(ROLE_USER, ROLE_AUTH_PASSWORD_PENDING)
                        .requestMatchers(matcher(WAREHOUSE_ROUTES))
                        .hasAnyAuthority(ROLE_USER, ROLE_WAREHOUSE)
                        .requestMatchers(matcher(DEVICE_ROUTES))
                        .access((authentication, context) ->
                                new AuthorizationDecision(deviceRouteAllowed(authentication)))
                        .anyRequest()
                        .hasAuthority(ROLE_USER))
                .exceptionHandling(e -> e.authenticationEntryPoint((request, response, ex) ->
                                ErrorResponses.write(response, 401, "token ausente", "TOKEN_MISSING"))
                        .accessDeniedHandler((request, response, ex) -> refuse(response)))
                .addFilterBefore(
                        new SessionAuthenticationFilter(properties.security(), sessions, publicRoutes),
                        AnonymousAuthenticationFilter.class)
                .addFilterAfter(new MvcAuditFilter(changeLog, json), AuthorizationFilter.class);
        return http.build();
    }

    /** the 403 of a route the caller's credentials cannot reach, with the reason the screens react to */
    private static void refuse(jakarta.servlet.http.HttpServletResponse response) throws java.io.IOException {
        CredentialsDTO c = Credentials.find().orElse(null);
        Set<String> roles = c == null ? Set.of() : c.roles();
        if (roles.contains(ROLE_AUTH_MFA_PENDING))
            ErrorResponses.write(
                    response,
                    403,
                    "Cadastre o aplicativo autenticador para continuar (obrigatório para o usuário master).",
                    "MFA_REQUIRED");
        else if (roles.contains(ROLE_AUTH_PASSWORD_PENDING))
            ErrorResponses.write(
                    response,
                    403,
                    "Sua senha venceu ou é provisória. Troque a senha para continuar.",
                    "PASSWORD_EXPIRED");
        else if (c != null && c.device() && roles.contains(ROLE_WAREHOUSE))
            ErrorResponses.write(response, 403, "rota não permitida", "WAREHOUSE_ROUTE_FORBIDDEN");
        else if (c != null && c.device())
            ErrorResponses.write(response, 403, "rota não permitida para dispositivo", "DEVICE_ROUTE_FORBIDDEN");
        else ErrorResponses.write(response, 403, "Sem permissão para esta operação.", "FORBIDDEN");
    }

    /** a panel user, or a device WITHOUT the warehouse credential (legacy Auth.authMW) */
    static boolean deviceRouteAllowed(Supplier<? extends Authentication> authentication) {
        Authentication a = authentication.get();
        if (a == null) return false;
        Set<String> roles = new java.util.HashSet<>();
        for (GrantedAuthority g : a.getAuthorities()) roles.add(g.getAuthority());
        return roles.contains(ROLE_USER) || roles.contains(ROLE_DEVICE) && !roles.contains(ROLE_WAREHOUSE);
    }

    static RequestMatcher matcher(List<String> patterns) {
        if (patterns.isEmpty()) return request -> false;
        return new OrRequestMatcher(patterns.stream()
                .map(p -> (RequestMatcher)
                        PathPatternRequestMatcher.withDefaults().matcher(p))
                .toList());
    }
}

package com.projecterp.ponto.security;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.exceptions.ErrorResponses;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.services.auth.SessionService;
import com.projecterp.ponto.services.credential.CredentialService;
import com.projecterp.ponto.utils.Roles;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/*
 * Authentication of the Spring MVC routes (ADR-004) with the same credentials as always, so the panel, the paired devices
 * and the integrations keep working without a new login or pairing:
 *   - "Authorization: Bearer <session token>" or the panel cookie projecterp_s (writes need the X-CSRF of that session);
 *   - "Authorization: Device <device token>", optionally with X-Almox (warehouse credential) and X-Colaborador
 *     (employee credential issued when the face is recognized).
 * Sessions and devices come from SessionService (master tables, jOOQ). A session whose master has no authenticator while
 * MFA_MASTER=1, or whose password expired, gets only a "pending" role (Roles.forPendingSession): the URL rules let it reach
 * just the routes that finish that and answer 403 MFA_REQUIRED / PASSWORD_EXPIRED elsewhere. A company asked in the
 * query (companyId) outside the caller's companies answers 403. The public routes are not filtered at all. No credential
 * = anonymous: the entry point answers 401.
 */
@Log4j2
public final class SessionAuthenticationFilter extends OncePerRequestFilter {
    /*
     * Contract headers: the English names are the new ones; the Portuguese ones (X-Almox, X-Colaborador) are still
     * accepted while the apps and the panel in use send them (review of the ml-7: switch the clients, then remove).
     */
    static final String WAREHOUSE_HEADER = "X-Warehouse";
    static final String LEGACY_WAREHOUSE_HEADER = "X-Almox";
    static final String EMPLOYEE_HEADER = "X-Employee-Credential";
    static final String LEGACY_EMPLOYEE_HEADER = "X-Colaborador";

    /** the value of the new header, or of the legacy one when the new one is missing */
    static String header(HttpServletRequest request, String name, String legacy) {
        String v = request.getHeader(name);
        return v != null && !v.isBlank() ? v : request.getHeader(legacy);
    }

    private static final Pattern DEVICE = Pattern.compile("^Device\\s+", Pattern.CASE_INSENSITIVE);
    private static final Pattern BEARER = Pattern.compile("^Bearer\\s+", Pattern.CASE_INSENSITIVE);
    private static final String DEVICE_LOGIN_PREFIX = "device:";

    /** devices already warned in the "aviso" mode (log only, once per device and per instance; decides nothing) */
    private static final Set<Long> WARNED_DEVICES = ConcurrentHashMap.newKeySet();

    private final ApiProperties.Security security;
    private final SessionService sessions;
    private final RequestMatcher publicRoutes;

    public SessionAuthenticationFilter(
            ApiProperties.Security security, SessionService sessions, RequestMatcher publicRoutes) {
        this.security = security;
        this.sessions = sessions;
        this.publicRoutes = publicRoutes;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicRoutes.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("authorization");
        header = header == null ? "" : header;
        CredentialsDTO credentials;
        try {
            credentials = DEVICE.matcher(header).find()
                    ? device(request, response, header)
                    : session(request, response, header);
        } catch (RuntimeException e) { // database down while reading the session: same answer as the legacy layer
            log.error(ExUtils.formatEx(e));
            ErrorResponses.write(response, 500, "Erro no servidor.", "INTERNAL_ERROR");
            return;
        }
        if (response.isCommitted()) return; // refused above
        if (credentials != null) {
            if (!companyInScope(request, credentials)) {
                ErrorResponses.write(response, 403, "Seu usuário não tem acesso a esta empresa.", "COMPANY_FORBIDDEN");
                return;
            }
            UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                    credentials,
                    null,
                    credentials.roles().stream()
                            .map(SimpleGrantedAuthority::new)
                            .toList());
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(request, response);
    }

    /* ------------------------------------------------------------------ panel and integrations (session) */
    private CredentialsDTO session(HttpServletRequest request, HttpServletResponse response, String header)
            throws IOException {
        String token = BEARER.matcher(header).replaceFirst("").trim();
        boolean viaCookie = false;
        if (token.isEmpty()) {
            token = SessionCookie.readCookie(request, SessionCookie.SESSION);
            viaCookie = !token.isEmpty();
        }
        if (token.isEmpty()) return null; // anonymous: 401 from the entry point
        if (viaCookie && !SessionCookie.csrfOk(request, token)) {
            ErrorResponses.write(
                    response, 403, "Pedido sem a confirmação de origem (CSRF). Recarregue a página.", "CSRF");
            return null;
        }
        SessionService.SessionInfo s = sessions.resolve(token);
        if (s == null) {
            ErrorResponses.write(response, 401, "sessão expirada", "SESSION_EXPIRED");
            return null;
        }
        Set<String> roles = s.mfaPending() || s.passwordExpired()
                ? Roles.forPendingSession(s.mfaPending())
                : Roles.forPanelUser(s.master(), s.manageUsers());
        return new CredentialsDTO(
                s.sessionId(),
                (long) s.userId(),
                s.login(),
                s.tenant(),
                schemaOf(s.tenant()),
                s.companyIds(),
                s.master(),
                false,
                null,
                Set.of(),
                roles,
                ClientRequest.ip(request));
    }

    /* ------------------------------------------------------------------ paired devices (app) */
    private CredentialsDTO device(HttpServletRequest request, HttpServletResponse response, String header)
            throws IOException {
        String token = DEVICE.matcher(header).replaceFirst("").trim();
        if (token.isEmpty()) {
            ErrorResponses.write(response, 401, "device token ausente", "DEVICE_TOKEN_MISSING");
            return null;
        }
        SessionService.DeviceInfo d = sessions.device(token);
        if (d == null) {
            ErrorResponses.write(response, 401, "dispositivo inválido", "DEVICE_INVALID");
            return null;
        }
        String ip = ClientRequest.ip(request);
        String warehouse = header(request, WAREHOUSE_HEADER, LEGACY_WAREHOUSE_HEADER);
        if (warehouse != null && !warehouse.isBlank()) {
            SessionService.WarehouseInfo w = warehouse(warehouse.trim(), d);
            if (w == null) {
                ErrorResponses.write(
                        response,
                        401,
                        "Credencial do almoxarifado vencida: entre de novo com internet.",
                        "WAREHOUSE_CREDENTIAL_EXPIRED");
                return null;
            }
            return new CredentialsDTO(
                    null,
                    (long) w.userId(),
                    w.login(),
                    d.tenant(),
                    schemaOf(d.tenant()),
                    w.companyIds(),
                    false,
                    true,
                    d.id(),
                    Set.of(),
                    Roles.forDevice(true),
                    ip);
        }
        sessions.touchDevice(d.id());
        return new CredentialsDTO(
                null,
                null,
                DEVICE_LOGIN_PREFIX + d.name(),
                d.tenant(),
                schemaOf(d.tenant()),
                d.companyIds(),
                false,
                true,
                d.id(),
                employeeCredential(request, d.tenant(), d.id()),
                Roles.forDevice(false),
                ip);
    }

    /** a broken credential store answers like an expired credential (as the legacy layer did) */
    private SessionService.WarehouseInfo warehouse(String credential, SessionService.DeviceInfo d) {
        try {
            return sessions.warehouse(credential, d.tenant(), d.id());
        } catch (RuntimeException e) {
            log.warn("Warehouse credential not checked: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    /**
     * Employees covered by the X-Colaborador credential (verified now). null = not enforced: the "aviso" mode lets an old
     * app without the credential through (logged once per device); services that serve employee data check this set.
     */
    private Set<Long> employeeCredential(HttpServletRequest request, String tenant, long deviceId) {
        String credential = header(request, EMPLOYEE_HEADER, LEGACY_EMPLOYEE_HEADER);
        if (credential == null || credential.isBlank()) {
            if (security.employeeCredentialRequired()) return Set.of();
            if (WARNED_DEVICES.add(deviceId))
                log.warn("[credential] device {} without the employee credential (old app)", deviceId);
            return null;
        }
        return CredentialService.verify(credential.trim(), tenant, deviceId, System.currentTimeMillis());
    }

    /* ------------------------------------------------------------------ helpers */
    /** a company asked in the query string has to be one of the caller's companies (legacy escopo.js, "empresa") */
    static boolean companyInScope(HttpServletRequest request, CredentialsDTO c) {
        if (c.companyIds() == null) return true;
        String[] asked = request.getParameterValues("companyId");
        if (asked == null) return true;
        for (String v : asked) {
            Integer id;
            try {
                id = Integer.valueOf(v.trim());
            } catch (NumberFormatException e) {
                continue; // not a number: the endpoint validation answers 400
            }
            if (!c.canReachCompany(id)) return false;
        }
        return true;
    }

    private static String schemaOf(String tenant) {
        TenantDatabases.Cfg cfg = TenantDatabases.cfg(tenant);
        if (cfg == null) throw new IllegalStateException("unknown tenant in the session");
        return cfg.schema();
    }
}

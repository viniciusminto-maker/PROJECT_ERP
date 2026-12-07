package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_ANONYMOUS;
import static com.projecterp.ponto.utils.Roles.ROLE_AUTH_MFA_PENDING;
import static com.projecterp.ponto.utils.Roles.ROLE_AUTH_PASSWORD_PENDING;
import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_MASTER;
import static com.projecterp.ponto.utils.Roles.ROLE_USER;

import com.projecterp.ponto.dtos.auth.ChangePasswordRequestDTO;
import com.projecterp.ponto.dtos.auth.LoginRequestDTO;
import com.projecterp.ponto.dtos.auth.MeDTO;
import com.projecterp.ponto.dtos.auth.MfaCodeRequestDTO;
import com.projecterp.ponto.dtos.auth.MfaDisableRequestDTO;
import com.projecterp.ponto.dtos.auth.MfaSecretDTO;
import com.projecterp.ponto.dtos.auth.MfaStartRequestDTO;
import com.projecterp.ponto.dtos.auth.MfaStatusDTO;
import com.projecterp.ponto.dtos.auth.RefreshRequestDTO;
import com.projecterp.ponto.dtos.auth.SessionResponseDTO;
import com.projecterp.ponto.dtos.auth.SwitchTenantRequestDTO;
import com.projecterp.ponto.dtos.auth.TokensDTO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.exceptions.ErrorResponses;
import com.projecterp.ponto.security.ClientRequest;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.SessionCookie;
import com.projecterp.ponto.services.auth.AuthService;
import com.projecterp.ponto.services.auth.MfaService;
import com.projecterp.ponto.services.auth.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/*
 * Authentication: login (password + authenticator code), refresh, logout, who am I, tenant switch (master), own password
 * and the authenticator (MFA). The panel ("X-Client: panel") gets the session in HttpOnly cookies (SessionCookie) and never
 * sees the tokens; the app and the integrations get them in the body. Contract old -> new: docs/contrato/auth.md.
 */
@RestController
@RequestMapping("/api/auth")
@Log4j2
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final MfaService mfaService;

    @Operation(summary = "Login with user, password and (MFA on) the authenticator code")
    @PostMapping("/login")
    @Secured(ROLE_ANONYMOUS)
    public ResponseEntity<SessionResponseDTO> login(@RequestBody @Valid LoginRequestDTO body) {
        SessionResponseDTO session = authService.login(body, ClientRequest.ip());
        if (!ClientRequest.panel()) return ResponseEntity.ok(session);
        return withCookies(SessionCookie.deliver(
                        session.token(),
                        session.refreshToken(),
                        SessionService.ACCESS_TTL,
                        SessionService.REFRESH_TTL,
                        ClientRequest.secure()))
                .body(session.withoutTokens());
    }

    @Operation(summary = "A new token pair for the refresh token (body or the panel cookie)")
    @PostMapping("/refresh")
    @Secured(ROLE_ANONYMOUS)
    public ResponseEntity<?> refresh(@RequestBody(required = false) @Valid RefreshRequestDTO body) {
        String token = body == null || body.refreshToken() == null
                ? ""
                : body.refreshToken().trim();
        boolean viaCookie = token.isEmpty();
        if (viaCookie) token = ClientRequest.refreshCookie();
        Optional<TokensDTO> renewed = authService.refresh(token);
        if (renewed.isEmpty()) {
            List<ResponseCookie> clear = viaCookie ? SessionCookie.clear(ClientRequest.secure()) : List.of();
            return withCookies(clear, HttpStatus.UNAUTHORIZED)
                    .body(ErrorResponses.body(401, "refresh inválido", "REFRESH_INVALID", null, null));
        }
        TokensDTO tokens = renewed.get();
        if (!viaCookie) return ResponseEntity.ok(tokens);
        return withCookies(SessionCookie.deliver(
                        tokens.token(),
                        tokens.refreshToken(),
                        SessionService.ACCESS_TTL,
                        SessionService.REFRESH_TTL,
                        ClientRequest.secure()))
                .body(tokens.withoutTokens());
    }

    @Operation(summary = "Ends the session of this token (header or cookie) and clears the panel cookies")
    @PostMapping("/logout")
    @Secured(ROLE_ANONYMOUS)
    public ResponseEntity<Void> logout() {
        authService.logout(ClientRequest.sessionToken());
        return withCookies(SessionCookie.clear(ClientRequest.secure()), HttpStatus.NO_CONTENT)
                .build();
    }

    @Operation(summary = "Who is calling (session or device)")
    @GetMapping("/me")
    @Secured({ROLE_USER, ROLE_DEVICE, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING})
    public MeDTO me() {
        return authService.me(Credentials.current(), ClientRequest.host(), ClientRequest.protocol());
    }

    @Operation(summary = "The master moves the session to another tenant (new tokens; the old session ends)")
    @PostMapping("/switchTenant")
    @Secured(ROLE_MASTER)
    public ResponseEntity<SessionResponseDTO> switchTenant(@RequestBody @Valid SwitchTenantRequestDTO body) {
        boolean viaCookie = ClientRequest.sessionInCookie();
        SessionResponseDTO session =
                authService.switchTenant(Credentials.current(), body.tenant(), ClientRequest.sessionToken());
        if (!viaCookie) return ResponseEntity.ok(session);
        return withCookies(SessionCookie.deliver(
                        session.token(),
                        session.refreshToken(),
                        SessionService.ACCESS_TTL,
                        SessionService.REFRESH_TTL,
                        ClientRequest.secure()))
                .body(session.withoutTokens());
    }

    @Operation(summary = "The user's own password (also with an expired or temporary password)")
    @PostMapping("/changePassword")
    @Secured({ROLE_USER, ROLE_AUTH_PASSWORD_PENDING})
    public MessageDTO changePassword(@RequestBody @Valid ChangePasswordRequestDTO body) {
        return authService.changePassword(
                Credentials.current(), body, ClientRequest.ip(), ClientRequest.sessionToken());
    }

    @Operation(summary = "Whether the authenticator is on and mandatory for this user")
    @GetMapping("/mfa")
    @Secured({ROLE_USER, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING})
    public MfaStatusDTO mfaStatus() {
        return mfaService.status(Credentials.current());
    }

    @Operation(summary = "Starts the authenticator enrollment (password again): secret and otpauth URI")
    @PostMapping("/mfa/start")
    @Secured({ROLE_USER, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING})
    public MfaSecretDTO mfaStart(@RequestBody @Valid MfaStartRequestDTO body) {
        return mfaService.start(Credentials.current(), body.password());
    }

    @Operation(summary = "Finishes the enrollment with a code of the app")
    @PostMapping("/mfa/activate")
    @Secured({ROLE_USER, ROLE_AUTH_MFA_PENDING, ROLE_AUTH_PASSWORD_PENDING})
    public MessageDTO mfaActivate(@RequestBody @Valid MfaCodeRequestDTO body) {
        return mfaService.activate(Credentials.current(), body.code());
    }

    @Operation(summary = "Turns the authenticator off (password + a current code)")
    @PostMapping("/mfa/disable")
    @Secured(ROLE_USER)
    public MessageDTO mfaDisable(@RequestBody @Valid MfaDisableRequestDTO body) {
        return mfaService.disable(Credentials.current(), body.password(), body.code());
    }

    private static ResponseEntity.BodyBuilder withCookies(List<ResponseCookie> cookies) {
        return withCookies(cookies, HttpStatus.OK);
    }

    private static ResponseEntity.BodyBuilder withCookies(List<ResponseCookie> cookies, HttpStatus status) {
        ResponseEntity.BodyBuilder b = ResponseEntity.status(status);
        for (ResponseCookie c : cookies) b.header(HttpHeaders.SET_COOKIE, c.toString());
        return b;
    }
}

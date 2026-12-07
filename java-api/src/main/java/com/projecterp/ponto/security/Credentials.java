package com.projecterp.ponto.security;

import java.util.Optional;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The credentials of the current request, as the authentication filter put them (hub-api pattern). */
public final class Credentials {
    private Credentials() {}

    public static Optional<CredentialsDTO> find() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof CredentialsDTO c ? Optional.of(c) : Optional.empty();
    }

    /** the caller's credentials; outside an authenticated request it is an error (never a default tenant) */
    public static CredentialsDTO current() {
        return find().orElseThrow(() -> new AuthenticationCredentialsNotFoundException("no authenticated request"));
    }

    /**
     * Runs work on behalf of credentials already authenticated, on another thread (a background job, the streamed answer
     * of the Maya): the jOOQ DAOs and the tenant data source read them from here. The previous context of the thread is
     * restored afterwards.
     */
    public static <T> T runAs(CredentialsDTO credentials, java.util.function.Supplier<T> work) {
        org.springframework.security.core.context.SecurityContext previous = SecurityContextHolder.getContext();
        org.springframework.security.core.context.SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                credentials,
                null,
                credentials.roles().stream()
                        .map(org.springframework.security.core.authority.SimpleGrantedAuthority::new)
                        .toList()));
        SecurityContextHolder.setContext(context);
        try {
            return work.get();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    /** login of the work no person started (scheduled jobs) */
    public static final String SYSTEM_LOGIN = "sistema";

    /**
     * The credentials a scheduled job runs with in one tenant: login "sistema", no session and no role. They only pick the
     * tenant's data source and schema (TenantRoutingDataSource / TenantDsl); no route accepts them.
     */
    public static CredentialsDTO system(String tenant, String schema) {
        return new CredentialsDTO(
                null,
                null,
                SYSTEM_LOGIN,
                tenant,
                schema,
                null,
                false,
                false,
                null,
                java.util.Set.of(),
                java.util.Set.of(),
                null);
    }

    /** a Runnable that runs the work with these credentials (background jobs started by a migrated route) */
    public static Runnable wrap(CredentialsDTO credentials, Runnable work) {
        return () -> runAs(credentials, () -> {
            work.run();
            return null;
        });
    }
}

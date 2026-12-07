package com.projecterp.ponto.security;

import com.projecterp.ponto.configuration.AppConfig;
import java.util.Locale;

/*
 * The tenants on a port of their own: /api/admin/* (tenants, database creation, cancel/activate, Saturno import) only
 * answers on the administration port (ADMIN_PORT, default 3100, a Tomcat connector bound to ADMIN_HOST, see Main). On the
 * public port those routes do not exist (404, the same as an unknown route). ADMIN_PORT=0 turns the split off.
 */
public final class AdminPort {
    private static final int DEFAULT_PORT = 3100;

    private AdminPort() {}

    public static int port() {
        try {
            return Integer.parseInt(
                    AppConfig.env("ADMIN_PORT", String.valueOf(DEFAULT_PORT)).trim());
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }

    static boolean isAdminRoute(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        return p.equals("/api/admin") || p.startsWith("/api/admin/");
    }

    /** false when an administration route came through the public port */
    public static boolean allows(String path, int localPort) {
        int adminPort = port();
        return adminPort <= 0 || !isAdminRoute(path) || localPort == adminPort;
    }
}

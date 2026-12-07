package com.projecterp.ponto.services.health;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/*
 * Health of the API (review A6): what failed at startup or while opening a tenant (API tables, migration, log lock,
 * unique NSR index) is registered here; /api/health answers "degraded": true and the server alert script mails it. The
 * technical detail stays in the log only. Static on purpose: the pool wiring and the startup tasks register problems
 * before (and outside) the Spring context.
 */
public final class HealthProblems {
    private static final Map<String, String> PROBLEMS = new ConcurrentHashMap<>();

    private HealthProblems() {}

    /** registers (detail != null) or clears (null) a problem */
    public static void problem(String where, String detail) {
        if (detail == null) PROBLEMS.remove(where);
        else PROBLEMS.put(where, detail);
    }

    public static Map<String, String> problems() {
        return Collections.unmodifiableMap(PROBLEMS);
    }

    public static boolean degraded() {
        return !PROBLEMS.isEmpty();
    }
}

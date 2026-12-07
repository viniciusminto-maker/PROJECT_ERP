package com.projecterp.ponto.configuration;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/*
 * Environment variables in English (ml-7, review #7 item 26) with the old Portuguese names still accepted: the server
 * .env and the systemd credentials have the old names, and nothing may stop starting. The English name wins when both
 * are set. Variables that were already in English (PORT, ADMIN_PORT, PG_*, CORS_ORIGINS, MFA_MASTER...) keep their name.
 */
public final class EnvAliases {
    private EnvAliases() {}

    /** English name -> old name */
    static final Map<String, String> ENGLISH_TO_LEGACY;

    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("PASSWORD_EXPIRY_DAYS", "SENHA_EXPIRA_DIAS");
        m.put("MFA_KEY", "MFA_CHAVE");
        m.put("EMPLOYEE_CREDENTIAL_MODE", "CREDENCIAL_COLABORADOR");
        m.put("ADMIN_INITIAL_PASSWORD", "ADMIN_SENHA_INICIAL");
        m.put("ADMIN_INITIAL_TENANT", "ADMIN_BASE_INICIAL");
        m.put("PANEL_ENV", "PAINEL_ENV");
        m.put("PG_TEMPLATE_TENANT", "PG_TENANT_MODELO");
        m.put("INTERNAL_HTTPS_P12", "HTTPS_INTERNO_P12");
        m.put("INTERNAL_HTTPS_PASSWORD", "HTTPS_INTERNO_SENHA");
        m.put("INTERNAL_HTTPS_PORT", "HTTPS_INTERNO_PORT");
        m.put("HOLIDAYS_API_TOKEN", "FERIADOS_TOKEN");
        m.put("AI_ENABLED", "IA_LIGADA");
        m.put("AI_MODEL", "IA_MODELO");
        m.put("AI_TIMEOUT_S", "IA_TIMEOUT_S");
        m.put("AI_GPU", "IA_GPU");
        m.put("AI_DATA", "IA_DADOS");
        m.put("CERT_PFX_PASSWORD_FILE", "CERT_PFX_SENHA_ARQ");
        m.put("DAY_OPENING", "ABERTURA_DIA");
        m.put("DAY_OPENING_ON_STARTUP", "ABERTURA_AO_SUBIR");
        m.put("LOG_FORMAT", "LOG_FORMATO");
        m.put("PROJECT_ERP_ROOT", "PROJECT_ERP_RAIZ");
        m.put("SATURNO_ALLOW_WRITE", "SATURNO_PERMITIR_ESCRITA");
        ENGLISH_TO_LEGACY = Collections.unmodifiableMap(m);
    }

    private static final Map<String, String> LEGACY_TO_ENGLISH = new LinkedHashMap<>();

    static {
        ENGLISH_TO_LEGACY.forEach((english, legacy) -> LEGACY_TO_ENGLISH.put(legacy, english));
    }

    /** the English name of a variable (itself when it has no alias) */
    public static String english(String name) {
        return LEGACY_TO_ENGLISH.getOrDefault(name, name);
    }

    /** the old name of an English variable, or null */
    public static String legacy(String englishName) {
        return ENGLISH_TO_LEGACY.get(englishName);
    }

    /** reads a variable by any of its names from a lookup (English first, then the old name) */
    public static String resolve(String name, java.util.function.Function<String, String> lookup) {
        String english = english(name);
        String v = lookup.apply(english);
        if (v != null) return v;
        String old = legacy(english);
        return old == null ? null : lookup.apply(old);
    }
}

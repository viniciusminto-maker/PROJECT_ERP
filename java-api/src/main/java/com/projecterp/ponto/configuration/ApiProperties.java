package com.projecterp.ponto.configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.boot.context.properties.bind.validation.ValidationBindHandler;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import org.springframework.validation.annotation.Validated;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/*
 * Typed configuration of the API (ml-7, review #7 item 26): every environment variable with one name, one type and one
 * default, validated when the application starts (a wrong value stops the startup instead of failing on the first
 * request). The values come from the environment / .env / systemd credentials through AppConfig, with the English names
 * and the old ones as aliases (EnvAliases): see fromEnvironment. New code injects this class; the legacy static code
 * still reads AppConfig.env until its module is migrated.
 */
@Validated
@ConfigurationProperties(prefix = "projecterp")
public record ApiProperties(
        @Valid @DefaultValue Server server,
        @Valid @DefaultValue Database database,
        @Valid @DefaultValue Security security,
        @Valid @DefaultValue Ai ai,
        @Valid @DefaultValue Jobs jobs,
        @DefaultValue Integrations integrations) {

    /** ports, panel and CORS */
    public record Server(
            @DefaultValue("3000") @Min(1) @Max(65535) int port,
            /* 0 = no separate admin port */
            @DefaultValue("3100") @Min(0) @Max(65535) int adminPort,
            @DefaultValue("127.0.0.1") @NotBlank String adminHost,
            @DefaultValue("") String corsOrigins,
            @DefaultValue("acme") @NotBlank String panelEnv,
            @DefaultValue("") String internalHttpsP12,
            @DefaultValue("") String internalHttpsPassword,
            @DefaultValue("3443") @Min(1) @Max(65535) int internalHttpsPort) {
        @Override
        public String toString() {
            return "Server[port=" + port + ", adminPort=" + adminPort + ", panelEnv=" + panelEnv + "]";
        }
    }

    /** PostgreSQL: the administrative user and the fixed tenants (per-tenant roles PG_USER_<TENANT> stay in TenantDatabases) */
    public record Database(
            @DefaultValue("127.0.0.1") @NotBlank String host,
            @DefaultValue("5432") @Min(1) @Max(65535) int port,
            @DefaultValue("postgres") @NotBlank String user,
            @DefaultValue("") String password,
            @DefaultValue("project_erp") @NotBlank String masterDatabase,
            @DefaultValue("project_erp_new") @Pattern(regexp = "^[A-Za-z_][A-Za-z0-9_]{0,62}$") String masterSchema,
            @DefaultValue("acme") @NotBlank String templateTenant,
            @DefaultValue("") String binDirectory,
            /* true only on a NEW installation: the master and the fixed tenants are created when missing (db/Migrations) */
            @DefaultValue("false") boolean createSchemas) {
        @Override
        public String toString() {
            return "Database[host=" + host + ", port=" + port + ", masterSchema=" + masterSchema + "]";
        }
    }

    /** passwords, MFA, the employee credential of the devices and the first admin */
    public record Security(
            @DefaultValue("90") @Min(1) @Max(3650) int passwordExpiryDays,
            @DefaultValue("false") boolean mfaMaster,
            @DefaultValue("") String mfaKey,
            /* exigir|require (default) or aviso|warn (emergency valve for old apps) */
            @DefaultValue("exigir") @Pattern(regexp = "(?i)exigir|aviso|require|warn") String employeeCredentialMode,
            @DefaultValue("") String adminInitialPassword,
            @DefaultValue("acme") String adminInitialTenant) {
        public boolean employeeCredentialRequired() {
            return !employeeCredentialMode.equalsIgnoreCase("aviso")
                    && !employeeCredentialMode.equalsIgnoreCase("warn");
        }

        @Override
        public String toString() {
            return "Security[mfaMaster=" + mfaMaster + "]";
        }
    }

    /**
     * Maya (local Ollama). enabled: AI_ENABLED=0 turns it off (on by default, as before); gpu: AI_GPU=0 runs the model
     * on the processor; data: AI_DATA=1 turns the data tools back on (off by the AI policy, only the manual and screens).
     */
    public record Ai(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("qwen2.5:3b") String model,
            @DefaultValue("120") @Min(1) int timeoutSeconds,
            @DefaultValue("http://localhost:11434") String ollamaUrl,
            @DefaultValue("true") boolean gpu,
            @DefaultValue("false") boolean data) {}

    /** scheduled jobs */
    public record Jobs(@DefaultValue("true") boolean dayOpening, @DefaultValue("false") boolean dayOpeningOnStartup) {}

    /** outside services: holiday APIs, Saturno, the PFX certificate of the AFD/AEJ signature */
    public record Integrations(
            @DefaultValue("") String holidaysApiToken,
            @DefaultValue("") String saturnoUser,
            @DefaultValue("") String saturnoPassword,
            @DefaultValue("") String saturnoCert,
            @DefaultValue("") String certPfx,
            @DefaultValue("") String certPfxPasswordFile,
            @DefaultValue("localhost") String saturnoServer,
            @DefaultValue("false") boolean saturnoAllowWrite) {
        @Override
        public String toString() {
            return "Integrations[holidaysToken=" + !holidaysApiToken.isEmpty() + "]";
        }
    }

    /** property name -> environment variable (English name; EnvAliases accepts the old one) */
    static final Map<String, String> VARIABLES = new LinkedHashMap<>();

    static {
        VARIABLES.put("projecterp.server.port", "PORT");
        VARIABLES.put("projecterp.server.admin-port", "ADMIN_PORT");
        VARIABLES.put("projecterp.server.admin-host", "ADMIN_HOST");
        VARIABLES.put("projecterp.server.cors-origins", "CORS_ORIGINS");
        VARIABLES.put("projecterp.server.panel-env", "PANEL_ENV");
        VARIABLES.put("projecterp.server.internal-https-p12", "INTERNAL_HTTPS_P12");
        VARIABLES.put("projecterp.server.internal-https-password", "INTERNAL_HTTPS_PASSWORD");
        VARIABLES.put("projecterp.server.internal-https-port", "INTERNAL_HTTPS_PORT");
        VARIABLES.put("projecterp.database.host", "PG_HOST");
        VARIABLES.put("projecterp.database.port", "PG_PORT");
        VARIABLES.put("projecterp.database.user", "PG_USER");
        VARIABLES.put("projecterp.database.password", "PG_PASSWORD");
        VARIABLES.put("projecterp.database.master-database", "PG_DB_MASTER");
        VARIABLES.put("projecterp.database.master-schema", "PG_SCHEMA_MASTER");
        VARIABLES.put("projecterp.database.template-tenant", "PG_TEMPLATE_TENANT");
        VARIABLES.put("projecterp.database.bin-directory", "PG_BIN");
        VARIABLES.put("projecterp.database.create-schemas", "DB_CREATE_SCHEMAS");
        VARIABLES.put("projecterp.security.password-expiry-days", "PASSWORD_EXPIRY_DAYS");
        VARIABLES.put("projecterp.security.mfa-master", "MFA_MASTER");
        VARIABLES.put("projecterp.security.mfa-key", "MFA_KEY");
        VARIABLES.put("projecterp.security.employee-credential-mode", "EMPLOYEE_CREDENTIAL_MODE");
        VARIABLES.put("projecterp.security.admin-initial-password", "ADMIN_INITIAL_PASSWORD");
        VARIABLES.put("projecterp.security.admin-initial-tenant", "ADMIN_INITIAL_TENANT");
        VARIABLES.put("projecterp.ai.enabled", "AI_ENABLED");
        VARIABLES.put("projecterp.ai.model", "AI_MODEL");
        VARIABLES.put("projecterp.ai.timeout-seconds", "AI_TIMEOUT_S");
        VARIABLES.put("projecterp.ai.ollama-url", "OLLAMA_URL");
        VARIABLES.put("projecterp.ai.gpu", "AI_GPU");
        VARIABLES.put("projecterp.ai.data", "AI_DATA");
        VARIABLES.put("projecterp.jobs.day-opening", "DAY_OPENING");
        VARIABLES.put("projecterp.jobs.day-opening-on-startup", "DAY_OPENING_ON_STARTUP");
        VARIABLES.put("projecterp.integrations.holidays-api-token", "HOLIDAYS_API_TOKEN");
        VARIABLES.put("projecterp.integrations.saturno-user", "SATURNO_USER");
        VARIABLES.put("projecterp.integrations.saturno-password", "SATURNO_PASSWORD");
        VARIABLES.put("projecterp.integrations.saturno-cert", "SATURNO_CERT");
        VARIABLES.put("projecterp.integrations.cert-pfx", "CERT_PFX");
        VARIABLES.put("projecterp.integrations.cert-pfx-password-file", "CERT_PFX_PASSWORD_FILE");
        VARIABLES.put("projecterp.integrations.saturno-server", "SATURNO_SERVER");
        VARIABLES.put("projecterp.integrations.saturno-allow-write", "SATURNO_ALLOW_WRITE");
    }

    /**
     * The same typed values (defaults and conversions of this record) BEFORE Spring starts: Main migrates the master and
     * the tenants ahead of SpringApplication.run, so the startup reads its settings here instead of AppConfig.env.
     * Validated like the bean (an invalid value stops the startup).
     */
    public static ApiProperties bind(Function<String, String> env) {
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            return new Binder(new MapConfigurationPropertySource(fromEnvironment(env)))
                    .bindOrCreate("projecterp", Bindable.of(ApiProperties.class), new ValidationBindHandler(validator));
        }
    }

    /*
     * Spring properties from the environment: only the variables that are set (and not empty) go in, so the defaults
     * above apply to the rest. "1"/"0" (the old switches) become true/false.
     */
    public static Map<String, Object> fromEnvironment(Function<String, String> env) {
        Map<String, Object> out = new LinkedHashMap<>();
        VARIABLES.forEach((property, variable) -> {
            String v = env.apply(variable);
            if (v == null || v.isEmpty()) return;
            boolean flag = SWITCHES.contains(property);
            out.put(property, flag && v.equals("1") ? "true" : flag && v.equals("0") ? "false" : v);
        });
        return out;
    }

    /** the on/off variables, written as 1/0 in the .env */
    private static final java.util.Set<String> SWITCHES = java.util.Set.of(
            "projecterp.security.strong-passwords",
            "projecterp.security.mfa-master",
            "projecterp.ai.enabled",
            "projecterp.ai.gpu",
            "projecterp.ai.data",
            "projecterp.jobs.day-opening",
            "projecterp.jobs.day-opening-on-startup",
            "projecterp.integrations.saturno-allow-write",
            "projecterp.database.create-schemas");
}

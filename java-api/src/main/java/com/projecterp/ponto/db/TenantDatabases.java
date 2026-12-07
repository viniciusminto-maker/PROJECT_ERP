package com.projecterp.ponto.db;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.exceptions.ApiUnavailableException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;

/*
 * Bases (tenants) e pools de conexão — o equivalente a dbconfig.js + getPool/getMasterPool/tenantCfg do server.js.
 * As bases criadas pela tela de novos clientes (tabela tenants_api) são relidas do banco: a API em Node
 * pode criar uma base nova enquanto esta está no ar, então a lista nunca fica velha mais que 30 s.
 */
public final class TenantDatabases {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(TenantDatabases.class);

    private TenantDatabases() {}

    public record Cfg(
            String id,
            String label,
            String host,
            int port,
            String user,
            String password,
            String database,
            String schema) {}

    private static final Map<String, Cfg> FIXED = new LinkedHashMap<>();
    private static volatile Map<String, Cfg> dynamicTenants = new LinkedHashMap<>();
    private static volatile long loadedAt = 0;
    private static final Map<String, HikariDataSource> POOLS = new ConcurrentHashMap<>();
    private static Cfg master;
    private static HikariDataSource masterPool;

    public static synchronized void init() {
        String host = AppConfig.env("PG_HOST", "127.0.0.1"),
                user = AppConfig.env("PG_USER", "postgres"),
                password = AppConfig.env("PG_PASSWORD", "");
        int port = Integer.parseInt(AppConfig.env("PG_PORT", "5432"));
        adminUser = user;
        adminPassword = password;
        FIXED.put(
                "acme",
                withRole(new Cfg(
                        "acme",
                        "Acme",
                        host,
                        port,
                        user,
                        password,
                        AppConfig.env("PG_DB_ACME", "project_erp"),
                        AppConfig.env("PG_SCHEMA_ACME", "project_erp_new"))));
        FIXED.put(
                "empresa2",
                withRole(new Cfg(
                        "empresa2",
                        "Empresa 2",
                        host,
                        port,
                        user,
                        password,
                        AppConfig.env("PG_DB_EMPRESA2", "project_erp_2"),
                        AppConfig.env("PG_SCHEMA_EMPRESA2", "project_erp_new"))));
        master = withRole(new Cfg(
                "master",
                "master",
                host,
                port,
                user,
                password,
                AppConfig.env("PG_DB_MASTER", "project_erp"),
                AppConfig.env("PG_SCHEMA_MASTER", "project_erp_new")));
    }

    /*
     * Papel do banco por cliente (revisão N5): PG_USER_<BASE> / PG_PASSWORD_<BASE> no .env (ex.: PG_USER_ACME, PG_USER_MASTER),
     * criados pelo projecterp-papeis.sh — cada papel só enxerga o próprio schema. Sem eles, usa PG_USER (como antes).
     * PG_USER continua sendo o administrativo: criar base nova (pg_dump/psql da base modelo).
     */
    private static String adminUser, adminPassword;

    public static String adminUser() {
        return adminUser;
    }

    public static String adminPassword() {
        return adminPassword == null ? "" : adminPassword;
    }

    static Cfg withRole(Cfg c) {
        String k = c.id().toUpperCase(java.util.Locale.ROOT), u = AppConfig.env("PG_USER_" + k);
        if (u == null || u.isEmpty()) return c;
        return new Cfg(
                c.id(),
                c.label(),
                c.host(),
                c.port(),
                u,
                AppConfig.env("PG_PASSWORD_" + k, ""),
                c.database(),
                c.schema());
    }

    public static String masterSchema() {
        return master.schema();
    }

    public static Map<String, Cfg> fixedTenants() {
        return FIXED;
    }

    public static DataSource masterPool() {
        if (masterPool == null)
            synchronized (TenantDatabases.class) {
                if (masterPool == null) masterPool = createPool(master, "master");
            }
        return masterPool;
    }

    /** tenantCfg(key): fixa, depois a criada pelo painel (relê do banco se não conhece) */
    public static Cfg cfg(String key) {
        if (key == null) return null;
        Cfg c = FIXED.get(key);
        if (c != null) return c;
        c = dynamicTenants().get(key);
        if (c == null && System.currentTimeMillis() - loadedAt > 2000) {
            reload();
            c = dynamicTenants.get(key);
        }
        return c;
    }

    private static Map<String, Cfg> dynamicTenants() {
        if (System.currentTimeMillis() - loadedAt > 30_000) reload();
        return dynamicTenants;
    }

    public static synchronized void reload() {
        try {
            var t = com.projecterp.ponto.jooq.entities.master.Tables.TENANTS_API;
            Map<String, Cfg> m = new LinkedHashMap<>();
            for (var x : MasterDsl.standalone(masterPool())
                    .select(t.DS_TENANT, t.DS_LABEL, t.DS_DATABASE, t.DS_SCHEMA)
                    .from(t)
                    .where(t.CK_ATIVO.isTrue())
                    .fetch()) {
                String id = x.value1();
                m.put(
                        id,
                        withRole(new Cfg(
                                id,
                                x.value2(),
                                master.host(),
                                master.port(),
                                adminUser,
                                adminPassword,
                                x.value3(),
                                x.value4())));
            }
            dynamicTenants = m;
        } catch (RuntimeException e) {
            /* tabela ainda não existe */
        }
        loadedAt = System.currentTimeMillis();
    }

    /** the tenants: [{id, label, database, schema, fixo}] (fixed ones first) */
    public static List<Map<String, Object>> list() {
        List<Map<String, Object>> l = new ArrayList<>();
        for (Cfg c : FIXED.values()) l.add(entry(c, true));
        for (Cfg c : dynamicTenants().values()) if (!FIXED.containsKey(c.id())) l.add(entry(c, false));

        return l;
    }

    private static Map<String, Object> entry(Cfg c, boolean fixed) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.id());
        m.put("label", c.label());
        m.put("database", c.database());
        m.put("schema", c.schema());
        m.put("fixo", fixed);
        return m;
    }

    /** the pool of a tenant, its base already migrated (503-like TENANT_UNAVAILABLE when the migration failed) */
    public static DataSource pool(String tenant) {
        HikariDataSource p = connections(tenant);
        if (!READY.contains(tenant)) prepare(tenant, p);
        return p;
    }

    /** the pool of a tenant, without migrating */
    private static HikariDataSource connections(String tenant) {
        HikariDataSource p = POOLS.get(tenant);
        if (p == null) {
            Cfg c = cfg(tenant);
            if (c == null) throw new IllegalStateException("tenant desconhecido: " + tenant);
            p = POOLS.computeIfAbsent(tenant, k -> createPool(c, k));
        }
        return p;
    }

    /**
     * At startup, BEFORE the API accepts requests (Main): migrates every known tenant (Flyway db/base) and checks its
     * locks. A tenant that fails stays unavailable (TENANT_UNAVAILABLE, /api/health degraded, detail in the log) and the
     * others go up; its next request tries once more, one thread at a time.
     * createFixedSchemas (projecterp.database.create-schemas, a NEW installation): the schema of a FIXED tenant is created
     * when missing; a tenant of tenants_api never is (a missing schema fails: TENANT_UNAVAILABLE).
     */
    public static void prepareAll(boolean createFixedSchemas) {
        for (Map<String, Object> t : list()) {
            String id = String.valueOf(t.get("id"));
            if (createFixedSchemas && FIXED.containsKey(id))
                try {
                    Migrations.createSchema(connections(id), cfg(id).schema());
                } catch (RuntimeException e) {
                    LOG.error(
                            "[tenant {}] schema creation failed: {}",
                            id,
                            ExUtils.formatEx(e)); // pool() below fails too
                }
            try {
                pool(id);
            } catch (RuntimeException e) {
                // already logged and registered in HealthProblems by prepare()
            }
        }
    }

    /** migrates the base and checks the locks once; concurrent requests of the same tenant wait for the first one */
    private static void prepare(String tenant, HikariDataSource p) {
        synchronized (PREPARE_LOCKS.computeIfAbsent(tenant, k -> new Object())) {
            if (READY.contains(tenant)) return;
            try {
                // a missing schema fails (TENANT_UNAVAILABLE): only prepareAll creates one, on a NEW installation
                Migrations.base(p, cfg(tenant).schema()); // every table, column and lock of the API (Flyway, db/base)
                Audit.checkLocks(p);
                READY.add(tenant);
                com.projecterp.ponto.services.health.HealthProblems.problem("base " + tenant, null);
            } catch (RuntimeException e) {
                LOG.error("[tenant {}] migration/locks failed: {}", tenant, ExUtils.formatEx(e));
                com.projecterp.ponto.services.health.HealthProblems.problem(
                        "base " + tenant, "migração ou travas falharam (detalhe no log)");
                throw new ApiUnavailableException(
                        "Base indisponível no momento. Tente de novo em instantes; se continuar, avise o suporte.",
                        "TENANT_UNAVAILABLE");
            }
        }
    }

    /** the standard configuration on this tenant's base while it is virgin (StandardConfiguration); false otherwise */
    public static boolean seedIfVirgin(String tenant) {
        Cfg c = cfg(tenant);
        return c != null && StandardConfiguration.seedIfVirgin(pool(tenant), c.schema());
    }

    /** tenants whose base is migrated and checked */
    private static final java.util.Set<String> READY = ConcurrentHashMap.newKeySet();

    private static final Map<String, Object> PREPARE_LOCKS = new ConcurrentHashMap<>();

    private static HikariDataSource createPool(Cfg c, String name) {
        HikariConfig h = new HikariConfig();
        h.setPoolName("pg-" + name);
        h.setJdbcUrl("jdbc:postgresql://" + c.host() + ":" + c.port() + "/" + c.database());
        h.setUsername(c.user());
        h.setPassword(c.password());
        h.setMaximumPoolSize(10);
        h.setMinimumIdle(0);
        h.setIdleTimeout(30_000);
        h.setConnectionTimeout(30_000); // pico (batidas em massa): espera mais antes de desistir de uma conexão
        h.setInitializationFailTimeout(-1); // banco fora do ar não impede a API de subir (igual ao Node)
        // parâmetro sem tipo (o Postgres deduz pelo SQL, como no node-pg) e o mesmo search_path
        h.addDataSourceProperty("stringtype", "unspecified");
        // revisão Q5: o schema vem de tenants_api; só nome simples entra no search_path
        if (c.schema() == null || !c.schema().matches("^[A-Za-z_][A-Za-z0-9_]{0,62}$"))
            throw new IllegalStateException("schema inválido para a base " + name);
        h.addDataSourceProperty("options", "-c search_path=" + c.schema() + ",public");
        h.addDataSourceProperty("ApplicationName", "projecterp-api-java");
        return new HikariDataSource(h);
    }

    /**
     * A short-lived pool of the ADMINISTRATIVE user (PG_USER) on a database of the server, without search_path: the
     * tenant creation (new schema, its migrations and the copy of the template's configuration). The caller closes it.
     */
    public static HikariDataSource adminPool(String database, int maxConnections) {
        HikariConfig h = new HikariConfig();
        h.setPoolName("pg-admin-" + database);
        h.setJdbcUrl("jdbc:postgresql://" + master.host() + ":" + master.port() + "/" + database);
        h.setUsername(adminUser);
        h.setPassword(adminPassword());
        h.setMaximumPoolSize(maxConnections);
        h.setMinimumIdle(0);
        h.addDataSourceProperty("stringtype", "unspecified");
        h.addDataSourceProperty("ApplicationName", "projecterp-api-java");
        return new HikariDataSource(h);
    }

    public static void close() {
        for (HikariDataSource p : POOLS.values()) p.close();
        if (masterPool != null) masterPool.close();
    }
}

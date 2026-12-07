package com.projecterp.ponto.db;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Locale;
import javax.sql.DataSource;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;

/*
 * PE-18: an EMPTY PostgreSQL reaches the current state with `migrate` alone (one track per database, as in the hub-api):
 * once the schema exists (created explicitly, as in a new installation or the tenant creation), db/base/V1 brings the
 * whole Saturno structure and V2..Vn follow; a second run changes nothing. Migrating never creates a schema by itself.
 * Runs where a disposable PostgreSQL exists (the CI "api" job sets PROJECT_ERP_FRESH_PG_URL); skipped elsewhere.
 */
@EnabledIfEnvironmentVariable(named = "PROJECT_ERP_FRESH_PG_URL", matches = ".+")
class FreshDatabaseMigrationTest {

    private static final String[] BASE_TABLES = {
        "hs_tb_01170",
        "hs_tb_01100",
        "hs_tb_01311",
        "dt_evento_acao_log",
        "faces",
        "solicitacoes_api",
        "epi_mov_api",
        "event_kinds"
    };
    private static final String[] MASTER_TABLES = {"usuarios_api", "tenants_api", "sessoes_api", "login_attempts_api"};

    @Test
    void emptyDatabaseReachesTheCurrentStateWithMigrateAlone() {
        DataSource ds = dataSource();
        DSLContext dsl = DSL.using(ds, SQLDialect.POSTGRES);
        String suffix = suffix();
        String tenant = "fresh_t_" + suffix, master = "fresh_m_" + suffix;
        try {
            Migrations.createSchema(ds, master);
            Migrations.createSchema(ds, tenant);
            Migrations.master(ds, master);
            Migrations.base(ds, tenant);

            for (String t : BASE_TABLES) assertTrue(tableExists(dsl, tenant, t), tenant + "." + t);
            assertTrue(routineExists(dsl, tenant, "calculo_001"), "calculo_001");
            for (String t : MASTER_TABLES) assertTrue(tableExists(dsl, master, t), master + "." + t);
            assertTrue(
                    dsl.fetchExists(selectOne()
                            .from(table(name("pg_catalog", "pg_constraint")))
                            .where(field(name("conrelid"))
                                    .eq(DSL.field(
                                            "to_regclass({0})::oid", Long.class, DSL.val(master + ".tenants_api")))
                                    .and(field(name("conname"), String.class).eq("ck_tenants_nomes_api")))),
                    "name rule on this master's tenants_api");

            // migrating never seeds configuration (review of #18: the tenant creation copies it from the template)
            assertEquals(0, dsl.fetchCount(table(name(tenant, "hs_tb_01120"))), "no parameter from the migrations");
            assertEquals(0, dsl.fetchCount(table(name(tenant, "hs_tb_01050"))), "no company from the migrations");

            long applied = dsl.fetchCount(
                    table(name(tenant, "migracoes_base_api")),
                    field(name("success"), Boolean.class).isTrue());
            assertEquals(
                    0,
                    dsl.fetchCount(
                            table(name(tenant, "migracoes_base_api")),
                            field(name("type"), String.class).eq("BASELINE")));

            // a second start changes nothing
            Migrations.base(ds, tenant);
            Migrations.master(ds, master);
            assertEquals(
                    applied,
                    dsl.fetchCount(
                            table(name(tenant, "migracoes_base_api")),
                            field(name("success"), Boolean.class).isTrue()));
        } finally {
            dsl.dropSchemaIfExists(name(tenant)).cascade().execute();
            dsl.dropSchemaIfExists(name(master)).cascade().execute();
        }
    }

    /* a new environment with the defaults: the master and the acme base in the SAME schema (master runs first, so the
     * base finds a schema that is not empty but has no structure: it must still run V1) */
    @Test
    void masterAndBaseInTheSameEmptySchema() {
        DataSource ds = dataSource();
        DSLContext dsl = DSL.using(ds, SQLDialect.POSTGRES);
        String shared = "fresh_s_" + suffix();
        try {
            Migrations.createSchema(ds, shared);
            Migrations.master(ds, shared);
            Migrations.base(ds, shared);
            for (String t : new String[] {"usuarios_api", "hs_tb_01170", "dt_evento_acao_log", "event_kinds"})
                assertTrue(tableExists(dsl, shared, t), shared + "." + t);
            assertTrue(routineExists(dsl, shared, "calculo_001"), "calculo_001");
        } finally {
            dsl.dropSchemaIfExists(name(shared)).cascade().execute();
        }
    }

    /* a schema that does not exist (wrong ds_schema, dropped schema, typo) fails instead of becoming an empty base */
    @Test
    void migratingNeverCreatesAMissingSchema() {
        DataSource ds = dataSource();
        DSLContext dsl = DSL.using(ds, SQLDialect.POSTGRES);
        String missing = "fresh_x_" + suffix();
        try {
            assertThrows(RuntimeException.class, () -> Migrations.base(ds, missing));
            assertFalse(
                    dsl.fetchExists(selectOne()
                            .from(table(name("information_schema", "schemata")))
                            .where(field(name("schema_name"), String.class).eq(missing))),
                    "schema must not be created");
        } finally {
            dsl.dropSchemaIfExists(name(missing)).cascade().execute();
        }
    }

    private static DataSource dataSource() {
        PGSimpleDataSource ds = new PGSimpleDataSource();
        ds.setUrl(System.getenv("PROJECT_ERP_FRESH_PG_URL"));
        ds.setUser(env("PROJECT_ERP_FRESH_PG_USER", "postgres"));
        ds.setPassword(env("PROJECT_ERP_FRESH_PG_PASSWORD", ""));
        return ds;
    }

    private static String suffix() {
        return Long.toString(System.nanoTime(), 36).toLowerCase(Locale.ROOT);
    }

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return v == null ? fallback : v;
    }

    private static boolean tableExists(DSLContext dsl, String schema, String table) {
        return dsl.fetchExists(selectOne()
                .from(table(name("information_schema", "tables")))
                .where(field(name("table_schema"), String.class)
                        .eq(schema)
                        .and(field(name("table_name"), String.class).eq(table))));
    }

    private static boolean routineExists(DSLContext dsl, String schema, String routine) {
        return dsl.fetchExists(selectOne()
                .from(table(name("information_schema", "routines")))
                .where(field(name("routine_schema"), String.class)
                        .eq(schema)
                        .and(field(name("routine_name"), String.class).eq(routine))));
    }
}

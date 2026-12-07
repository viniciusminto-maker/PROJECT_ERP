package com.projecterp.ponto.db;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

/*
 * Versioned migrations (Flyway), ONE track per database (PE-18, the hub-api pattern), each with its own history table
 * (the master and the acme base may share a schema):
 *   - master:      classpath:db/master  -> <schema>.migracoes_master_api
 *   - tenant base: classpath:db/base    -> <schema>.migracoes_base_api
 * An EMPTY schema reaches the current state with `migrate` alone: db/base/V1 carries the whole Saturno structure (FROZEN:
 * generated once by tools/flyway/estrutura-base.js of the PROJECT_ERP monorepo, never regenerated), then V2..Vn. A base
 * already in use has V1 recorded as BASELINE ("estrutura existente em 29/10/2026"), so V1 never runs there.
 * Migrating NEVER creates a schema (createSchemas(false), as the hub-api FlywayConfiguration): a wrong ds_schema, a
 * dropped schema or a typo in PG_SCHEMA_* fails the startup/tenant (TENANT_UNAVAILABLE) instead of becoming an empty base
 * that answers healthy. A schema is created only where an empty one is intended: the tenant creation
 * (TenantProvisioningDAO.createStructure) and a NEW installation with DB_CREATE_SCHEMAS=true (ApiProperties database.createSchemas, passed down by Main) (the master and the fixed
 * tenants of the environment, never a tenant of tenants_api).
 * Every table, column, index and lock of the API lives here (ml-7: no DDL at run time). A structure change is a NEW file
 * V<n>__description.sql; a published file is never edited.
 * The renames to English (classpath:db/rename/...) are written but OFF until every module uses the new names: see
 * docs/contrato/banco.md, "Como ligar".
 */
public final class Migrations {
    private Migrations() {}

    /** turns on db/rename/{base,master} (tables and columns in English); false until every module is migrated */
    static final boolean ENGLISH_NAMES = false;

    public static void master(DataSource ds, String schema) {
        migrate(ds, schema, "migracoes_master_api", locations("db/master", "db/rename/master"), "1");
    }

    /** creates an empty schema (explicit step: new installation or tenant creation); nothing happens if it exists */
    public static void createSchema(DataSource ds, String schema) {
        DSL.using(ds, SQLDialect.POSTGRES)
                .createSchemaIfNotExists(DSL.name(schema))
                .execute();
    }

    /*
     * A schema without history is baselined at V1 ONLY when the Saturno structure is already there (the bases that came
     * from the pg_dump). A schema that is not empty but has no structure (the master tables in the same schema, as in a
     * new environment where PG_SCHEMA_MASTER = the base schema) is baselined at 0, so V1 (the structure) still runs.
     */
    public static void base(DataSource ds, String schema) {
        migrate(
                ds,
                schema,
                "migracoes_base_api",
                locations("db/base", "db/rename/base"),
                hasSaturnoStructure(ds, schema) ? "1" : "0");
    }

    /** the structure V1 creates (hs_tb_01170, the people table) already exists in the schema */
    static boolean hasSaturnoStructure(DataSource ds, String schema) {
        return DSL.using(ds, SQLDialect.POSTGRES)
                .fetchExists(DSL.selectOne()
                        .from(DSL.table(DSL.name("information_schema", "tables")))
                        .where(DSL.field(DSL.name("table_schema"), String.class)
                                .eq(schema)
                                .and(DSL.field(DSL.name("table_name"), String.class)
                                        .eq("hs_tb_01170"))));
    }

    static String[] locations(String folder, String renameFolder) {
        return ENGLISH_NAMES
                ? new String[] {"classpath:" + folder, "classpath:" + renameFolder}
                : new String[] {"classpath:" + folder};
    }

    static void migrate(DataSource ds, String schema, String table, String[] locations, String baselineVersion) {
        Flyway flyway = Flyway.configure()
                .dataSource(ds)
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(false) // never creates a schema: see createSchema (explicit step)
                .table(table)
                .locations(locations)
                .baselineOnMigrate(true)
                .baselineVersion(baselineVersion)
                .baselineDescription(
                        "1".equals(baselineVersion) ? "estrutura existente em 29/10/2026" : "schema sem a estrutura")
                .placeholderReplacement(false)
                .load();
        flyway.migrate(); // validates first: an edited published file stops here (no automatic repair)
    }
}

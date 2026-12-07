package com.projecterp.ponto.dao.schedule;

import static com.projecterp.ponto.jooq.entities.master.Tables.DISPOSITIVOS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.SESSOES_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static org.jooq.impl.DSL.function;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.length;

import com.projecterp.ponto.db.MasterDsl;
import com.projecterp.ponto.db.Migrations;
import com.projecterp.ponto.db.TenantDatabases;
import java.time.LocalDateTime;
import java.util.List;
import javax.sql.DataSource;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.impl.DSL;

/*
 * The master tasks that run BEFORE the API opens its port (Main -> StartupMigrations.run): API tables (Flyway db/master), tokens kept only by their hash, the first admin. jOOQ over the
 * generated master tables (MasterDsl.standalone: the Spring context does not exist yet at that point).
 */
public final class MasterSchemaDAO {
    private MasterSchemaDAO() {}

    /** an old plain session token (96 characters) becomes its SHA-256 hex */
    private static final int PLAIN_SESSION_TOKEN_LENGTH = 96;

    /** the first admin is born with an expired password (changes it at the first access) */
    private static final LocalDateTime EXPIRED_PASSWORD = LocalDateTime.of(1970, 1, 1, 0, 0);

    public record DeviceToken(int id, String token) {}

    public static DataSource masterPool() {
        return TenantDatabases.masterPool();
    }

    public static String masterSchema() {
        return TenantDatabases.masterSchema();
    }

    public static void reloadTenants() {
        TenantDatabases.reload();
    }

    /** versioned migrations (db/master) */
    public static void migrate(DataSource pool, String schema) {
        Migrations.master(pool, schema);
    }

    private static DSLContext dsl(DataSource pool) {
        return MasterDsl.standalone(pool);
    }

    public static boolean schemaExists(DataSource pool, String schema) {
        return dsl(pool)
                .fetchExists(DSL.selectOne()
                        .from(DSL.table(DSL.name("information_schema", "schemata")))
                        .where(DSL.field(DSL.name("schema_name"), String.class).eq(schema)));
    }

    /* ---------------- tokens only by their hash ---------------- */

    private static Field<String> sha256Hex(Field<String> text) {
        return function(
                "encode",
                String.class,
                function("sha256", byte[].class, function("convert_to", byte[].class, text, inline("UTF8"))),
                inline("hex"));
    }

    public static int hashSessionTokens(DataSource pool) {
        return dsl(pool)
                .update(SESSOES_API)
                .set(SESSOES_API.DS_TOKEN, sha256Hex(SESSOES_API.DS_TOKEN))
                .set(SESSOES_API.DS_REFRESH, sha256Hex(SESSOES_API.DS_REFRESH))
                .where(length(SESSOES_API.DS_TOKEN).eq(PLAIN_SESSION_TOKEN_LENGTH))
                .execute();
    }

    public static List<DeviceToken> plainDeviceTokens(DataSource pool) {
        return dsl(pool)
                .select(DISPOSITIVOS_API.PK_ID_DISPOSITIVO, DISPOSITIVOS_API.DS_TOKEN)
                .from(DISPOSITIVOS_API)
                .where(DISPOSITIVOS_API.DS_TOKEN.like("dvc\\_%"))
                .fetch(r -> new DeviceToken(r.value1(), r.value2()));
    }

    public static void saveDeviceToken(DataSource pool, int id, String hash, String encrypted) {
        dsl(pool)
                .update(DISPOSITIVOS_API)
                .set(DISPOSITIVOS_API.DS_TOKEN, hash)
                .set(DISPOSITIVOS_API.DS_TOKEN_CIFRADO, encrypted)
                .where(DISPOSITIVOS_API.PK_ID_DISPOSITIVO.eq(id))
                .execute();
    }

    /* ---------------- first admin ---------------- */

    /** ck_master of the "admin" user; null when there is no admin */
    public static Boolean adminIsMaster(DataSource pool) {
        Record1<Boolean> r = dsl(pool)
                .select(USUARIOS_API.CK_MASTER)
                .from(USUARIOS_API)
                .where(USUARIOS_API.DS_LOGIN.eq("admin"))
                .fetchOne();
        return r == null ? null : Boolean.TRUE.equals(r.value1());
    }

    public static void insertAdmin(DataSource pool, String hash, String off, String tenant) {
        dsl(pool)
                .insertInto(USUARIOS_API)
                .set(USUARIOS_API.DS_LOGIN, "admin")
                .set(USUARIOS_API.DS_SENHA, hash)
                .set(USUARIOS_API.DS_SENHA_OFF, off)
                .set(USUARIOS_API.DS_TENANT, tenant)
                .set(USUARIOS_API.CK_MASTER, true)
                .set(USUARIOS_API.DT_SENHA, EXPIRED_PASSWORD)
                .execute();
    }

    public static void makeAdminMaster(DataSource pool) {
        dsl(pool)
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_MASTER, true)
                .set(USUARIOS_API.CK_ATIVO, true)
                .where(USUARIOS_API.DS_LOGIN.eq("admin"))
                .execute();
    }

    public static int userCount(DataSource pool) {
        return dsl(pool).fetchCount(USUARIOS_API);
    }

    /**
     * The database prerequisite (deploy/sql/prerequisito-banco.sql) is in place: integer -> boolean also converts in
     * assignments (pg_cast.castcontext = 'a'). The Saturno routines write 0/1 into boolean ck_* columns and fail without
     * it (e.g. the manual posting, calculo_011).
     */
    public static boolean booleanAssignmentCast(DataSource pool) {
        var cast = DSL.table(DSL.name("pg_catalog", "pg_cast")).as("c");
        var source = DSL.table(DSL.name("pg_catalog", "pg_type")).as("s");
        var target = DSL.table(DSL.name("pg_catalog", "pg_type")).as("t");
        String context = dsl(pool)
                .select(DSL.field(DSL.name("c", "castcontext"), String.class))
                .from(cast)
                .join(source)
                .on(DSL.field(DSL.name("s", "oid")).eq(DSL.field(DSL.name("c", "castsource"))))
                .join(target)
                .on(DSL.field(DSL.name("t", "oid")).eq(DSL.field(DSL.name("c", "casttarget"))))
                .where(DSL.field(DSL.name("s", "typname"), String.class).eq("int4"))
                .and(DSL.field(DSL.name("t", "typname"), String.class).eq("bool"))
                .fetchOne(0, String.class);
        return "a".equals(context);
    }
}

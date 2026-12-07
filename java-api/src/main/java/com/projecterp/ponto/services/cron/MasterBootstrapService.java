package com.projecterp.ponto.services.cron;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.dao.schedule.MasterSchemaDAO;
import com.projecterp.ponto.security.PasswordPolicy;
import com.projecterp.ponto.security.Passwords;
import java.util.function.Consumer;
import javax.sql.DataSource;

/*
 * Master tasks outside the routes: ensureTables() (Flyway db/master, tokens only by their hash, first admin), run BEFORE
 * the API opens its port (cron/StartupMigrations). The database access is in MasterSchemaDAO (jOOQ).
 */
public final class MasterBootstrapService {
    private MasterBootstrapService() {}

    /** createSchema: a NEW installation (projecterp.database.create-schemas) creates the master schema when missing */
    public static void ensureTables(Consumer<String> info, boolean createSchema) {
        DataSource pool = MasterSchemaDAO.masterPool();
        String sch = MasterSchemaDAO.masterSchema();
        if (!MasterSchemaDAO.schemaExists(pool, sch)) {
            if (!createSchema)
                throw new IllegalStateException(
                        "Master schema \"" + sch
                                + "\" does not exist (check PG_SCHEMA_MASTER; on a NEW installation set DB_CREATE_SCHEMAS=true)");
            com.projecterp.ponto.db.Migrations.createSchema(pool, sch);
            info.accept("   Master schema \"" + sch + "\" created (DB_CREATE_SCHEMAS=true, new installation)");
        }
        // every table and column of the API in the master comes from the Flyway migrations (db/master), before the rest
        MasterSchemaDAO.migrate(pool, sch);
        MasterSchemaDAO.reloadTenants();
        hashTokens(pool, info); // after every column

        // instalação nova: cria o admin (master) com senha ALEATÓRIA (ou ADMIN_SENHA_INICIAL do .env), mostrada uma
        // única vez no log.
        Boolean adminIsMaster = MasterSchemaDAO.adminIsMaster(pool);
        if (adminIsMaster == null) {
            String env = AppConfig.env("ADMIN_INITIAL_PASSWORD");
            String initialPassword = env != null && !env.isEmpty() ? env : PasswordPolicy.generate(14);
            // nasce vencida: troca no primeiro acesso
            MasterSchemaDAO.insertAdmin(
                    pool,
                    Passwords.hash(initialPassword),
                    Passwords.off(initialPassword),
                    AppConfig.env("ADMIN_INITIAL_TENANT", "acme"));
            // a senha NÃO vai para o log (journald guarda 180 dias): fica num arquivo que só o dono do serviço lê, para
            // apagar depois
            String where = "(ADMIN_INITIAL_PASSWORD)";
            if (env == null || env.isEmpty()) {
                java.nio.file.Path f = AppConfig.root().resolve("admin-senha-inicial.txt");
                try {
                    java.nio.file.Files.writeString(f, initialPassword + "\n", java.nio.charset.StandardCharsets.UTF_8);
                    try {
                        java.nio.file.Files.setPosixFilePermissions(
                                f, java.nio.file.attribute.PosixFilePermissions.fromString("rw-------"));
                    } catch (UnsupportedOperationException ignored) {
                        /* Windows */
                    }
                    where = "in the file " + f + " (delete it after the first login)";
                } catch (java.io.IOException e) {
                    where = "the file could not be written (" + e.getMessage()
                            + "): set ADMIN_INITIAL_PASSWORD and restart";
                }
            }
            info.accept("   User \"admin\" created. Initial password " + where + ", changed at the first login.");
        } else if (!adminIsMaster) MasterSchemaDAO.makeAdminMaster(pool);
        info.accept("   " + MasterSchemaDAO.userCount(pool) + " user(s) in " + sch + ".usuarios_api");
    }

    /*
     * Tokens no banco só pelo HASH (SHA-256): quem lê o banco não consegue usar uma sessão nem um aparelho.
     * Sessões (token/refresh com 96 caracteres = texto puro antigo) viram o hash; quem está logado continua logado.
     * Aparelhos (dvc_...): hash para conferir + o token CIFRADO (chave do MFA) só para mostrar o QR de novo.
     */
    static void hashTokens(DataSource pool, Consumer<String> info) {
        long n = MasterSchemaDAO.hashSessionTokens(pool);
        int d = 0;
        for (MasterSchemaDAO.DeviceToken x : MasterSchemaDAO.plainDeviceTokens(pool)) {
            String t = x.token();
            MasterSchemaDAO.saveDeviceToken(
                    pool,
                    x.id(),
                    com.projecterp.ponto.utils.HashUtils.sha256Hex(t),
                    com.projecterp.ponto.security.Mfa.encrypt(t));
            d++;
        }
        if (n > 0 || d > 0)
            info.accept("   Tokens stored by their hash only: " + n + " session(s), " + d + " device(s)");
    }
}

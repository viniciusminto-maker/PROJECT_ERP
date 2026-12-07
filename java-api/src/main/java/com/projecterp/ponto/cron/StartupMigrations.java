package com.projecterp.ponto.cron;

import com.projecterp.ponto.dao.schedule.MasterSchemaDAO;
import com.projecterp.ponto.services.cron.MasterBootstrapService;
import com.projecterp.ponto.services.health.HealthProblems;
import java.util.Map;

/*
 * What runs BEFORE the API opens its port (Main, ahead of SpringApplication.run): the master migrations, tokens only by
 * their hash and the first admin (MasterBootstrapService), then every tenant base (TenantDatabases.prepareAll). Static on
 * purpose: the Spring context does not exist yet. The scheduled work is in the Spring jobs of this package
 * (SessionCleanupJob, DayOpeningJob, FiscalArpMigrationJob, CaepiJob, HolidayCacheJob).
 */
public final class StartupMigrations {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(StartupMigrations.class);

    private StartupMigrations() {}

    /**
     * Before the API accepts requests (Main, ahead of SpringApplication.run): the master migrations and the first admin,
     * then every tenant base (TenantDatabases.prepareAll). A failure is logged and shows in /api/health.
     * createSchemas = projecterp.database.create-schemas (DB_CREATE_SCHEMAS): a NEW installation creates the master and the
     * fixed tenants when missing.
     */
    public static void run(boolean createSchemas) {
        try {
            MasterBootstrapService.ensureTables(LOG::info, createSchemas);
            StringBuilder b = new StringBuilder();
            for (Map<String, Object> t : com.projecterp.ponto.db.TenantDatabases.list())
                b.append(b.length() > 0 ? ", " : "").append(t.get("id"));
            LOG.info("   Tabelas de API ok — bases: " + b + " — master: admin");
        } catch (RuntimeException e) {
            LOG.error("   Bootstrap: " + com.projecterp.ponto.exceptions.ExUtils.formatEx(e));
            HealthProblems.problem("subida", "tabelas/migrações do master (detalhe no log)"); // A6: /api/health 503
            return;
        }
        com.projecterp.ponto.db.TenantDatabases.prepareAll(createSchemas);
        seedTemplate();
        checkDatabasePrerequisite();
    }

    /**
     * A new installation: the template base (PG_TEMPLATE_TENANT), while VIRGIN, gets the standard configuration
     * (db/StandardConfiguration); every base created by the screen copies from it. A base in use never changes. A
     * failure is logged and shows in /api/health; the API still goes up.
     */
    static void seedTemplate() {
        String template = com.projecterp.ponto.services.tenants.TenantsService.templateTenant();
        try {
            if (com.projecterp.ponto.db.TenantDatabases.seedIfVirgin(template))
                LOG.info("   Template base \"" + template + "\" was virgin: standard configuration loaded (parameters,"
                        + " events, standard company, example employee)");
            HealthProblems.problem("configuração padrão", null);
        } catch (RuntimeException e) {
            LOG.error("   Standard configuration of the template base " + template + ": "
                    + com.projecterp.ponto.exceptions.ExUtils.formatEx(e));
            HealthProblems.problem("configuração padrão", "base modelo sem configuração (detalhe no log)");
        }
    }

    /** without the prerequisite the routines that write 0/1 into boolean columns fail: /api/health shows it (alert) */
    static void checkDatabasePrerequisite() {
        try {
            if (MasterSchemaDAO.booleanAssignmentCast(MasterSchemaDAO.masterPool())) {
                HealthProblems.problem("pré-requisito do banco", null);
                return;
            }
            LOG.error("   Database prerequisite missing: run deploy/sql/prerequisito-banco.sql as superuser (once per"
                    + " database); routines that write 0/1 into boolean columns (e.g. manual posting) fail without it");
            HealthProblems.problem(
                    "pré-requisito do banco", "cast integer->boolean ausente (deploy/sql/prerequisito-banco.sql)");
        } catch (RuntimeException e) {
            LOG.warn("   Database prerequisite not checked: " + com.projecterp.ponto.exceptions.ExUtils.formatEx(e));
        }
    }
}

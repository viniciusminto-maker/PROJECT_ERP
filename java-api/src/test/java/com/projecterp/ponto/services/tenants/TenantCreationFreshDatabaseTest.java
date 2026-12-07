package com.projecterp.ponto.services.tenants;

import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.dao.tenants.TenantProvisioningDAO;
import com.projecterp.ponto.db.Migrations;
import com.projecterp.ponto.db.StandardConfiguration;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.lang.reflect.Constructor;
import java.time.LocalDate;
import java.util.Locale;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/*
 * Review of #18: a NEW installation end to end against a real PostgreSQL. The template base gets the standard
 * configuration (db/seed, only while virgin); a tenant created by the screen (createStructure + copyConfiguration with
 * the sample company and people, the default path) is born from the template, and its structure step alone (Flyway)
 * seeds nothing, so neither the sample company nor a Saturno import collides with anything.
 * Runs where a disposable PostgreSQL exists (PROJECT_ERP_FRESH_PG_URL, the "api" job of .github/workflows/api.yml).
 */
@EnabledIfEnvironmentVariable(named = "PROJECT_ERP_FRESH_PG_URL", matches = ".+")
class TenantCreationFreshDatabaseTest {

    @Test
    void newInstallationTemplateIsSeededAndANewTenantWithSampleDataCopiesIt() throws Exception {
        String suffix = Long.toString(System.nanoTime(), 36).toLowerCase(Locale.ROOT);
        String template = "fresh_tpl_" + suffix, tenant = "fresh_new_" + suffix;
        try (HikariDataSource ds = pool()) {
            DSLContext dsl = DSL.using(ds, SQLDialect.POSTGRES);
            try {
                Migrations.createSchema(ds, template);
                Migrations.base(ds, template);
                assertTrue(StandardConfiguration.isVirgin(ds, template));
                assertTrue(StandardConfiguration.seedIfVirgin(ds, template), "virgin template is seeded");
                assertFalse(StandardConfiguration.seedIfVirgin(ds, template), "a second start changes nothing");
                assertEquals(14, count(dsl, template, "hs_tb_01120"), "standard parameters");
                assertEquals(1, count(dsl, template, "hs_tb_01050"), "standard company");
                assertEquals(1, count(dsl, template, "hs_tb_01170"), "example employee");
                assertTrue(
                        dsl.fetchCount(
                                        table(name(template, "hs_tb_01100")),
                                        DSL.substring(field(name("ds_desc_01100"), String.class), 1, 11)
                                                .eq("HORA EXTRA "))
                                > 0,
                        "overtime events (the parameter wizard copies them)");

                try (TenantProvisioningDAO.Session s = session()) {
                    s.createStructure(tenant);
                    assertTrue(StandardConfiguration.isVirgin(ds, tenant), "the structure step seeds nothing");
                    LocalDate today = LocalDate.now();
                    s.copyConfiguration(
                            template,
                            tenant,
                            TenantCreationService.CONFIGURATION_TABLES,
                            new TenantProvisioningDAO.SampleCompany(
                                    "Teste",
                                    today.withDayOfMonth(1),
                                    today.withDayOfMonth(today.lengthOfMonth()),
                                    TenantCreationService.SAMPLE_PEOPLE));
                }
                assertEquals(14, count(dsl, tenant, "hs_tb_01120"), "parameters copied from the template");
                assertEquals(1, count(dsl, tenant, "hs_tb_01050"), "sample company");
                assertEquals(2, count(dsl, tenant, "hs_tb_01060"), "sample departments");
                assertEquals(
                        TenantCreationService.SAMPLE_PEOPLE.size(),
                        count(dsl, tenant, "hs_tb_01170"),
                        "sample people from the example employee");
            } finally {
                dsl.dropSchemaIfExists(name(tenant)).cascade().execute();
                dsl.dropSchemaIfExists(name(template)).cascade().execute();
            }
        }
    }

    private static int count(DSLContext dsl, String schema, String t) {
        return dsl.fetchCount(table(name(schema, t)));
    }

    /** the creation session (its constructor is private: the API opens it on the admin pool of a database) */
    private static TenantProvisioningDAO.Session session() throws Exception {
        HikariDataSource own = pool();
        Constructor<TenantProvisioningDAO.Session> c =
                TenantProvisioningDAO.Session.class.getDeclaredConstructor(HikariDataSource.class);
        c.setAccessible(true);
        return c.newInstance(own);
    }

    private static HikariDataSource pool() {
        HikariConfig h = new HikariConfig();
        h.setJdbcUrl(System.getenv("PROJECT_ERP_FRESH_PG_URL"));
        h.setUsername(env("PROJECT_ERP_FRESH_PG_USER", "postgres"));
        h.setPassword(env("PROJECT_ERP_FRESH_PG_PASSWORD", ""));
        h.setMaximumPoolSize(3);
        return new HikariDataSource(h);
    }

    private static String env(String name, String fallback) {
        String v = System.getenv(name);
        return v == null ? fallback : v;
    }
}

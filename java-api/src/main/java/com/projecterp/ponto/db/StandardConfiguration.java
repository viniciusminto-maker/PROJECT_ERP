package com.projecterp.ponto.db;

import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

/*
 * The standard configuration of the TEMPLATE base on a new installation (db/seed/configuracao-padrao.sql): the Saturno
 * configuration catalog every base created by the screen copies from the template (events, parameters, schedules...),
 * a fictitious standard company and a fictitious example employee. NOT a Flyway migration (review of #18): db/base runs
 * in every schema, also inside the tenant creation, where it would collide with the copy and the Saturno import. Here it
 * runs only on the template base (PG_TEMPLATE_TENANT) and only while it is VIRGIN (no events, parameters nor company):
 * every base in use stays as it is, and new tenants keep copying from the template (PE-19).
 */
public final class StandardConfiguration {
    static final String RESOURCE = "/db/seed/configuracao-padrao.sql";

    private StandardConfiguration() {}

    /** no events, parameters nor company: a base nobody configured yet */
    public static boolean isVirgin(DataSource ds, String schema) {
        DSLContext dsl = DSL.using(ds, SQLDialect.POSTGRES);
        for (String t : new String[] {"hs_tb_01100", "hs_tb_01120", "hs_tb_01050"})
            if (dsl.fetchExists(table(name(schema, t)))) return false;
        return true;
    }

    /** fills a virgin base with the standard configuration, in one transaction; false when the base is not virgin */
    public static boolean seedIfVirgin(DataSource ds, String schema) {
        if (!isVirgin(ds, schema)) return false;
        String sql = script();
        DSL.using(ds, SQLDialect.POSTGRES).transaction(cfg -> {
            DSLContext tx = cfg.dsl();
            // the script uses unqualified names: only this schema, for this transaction
            tx.execute(
                    "SELECT set_config('search_path', {0}, true)",
                    DSL.val(DSL.name(schema).toString()));
            tx.execute(sql);
        });
        return true;
    }

    static String script() {
        try (InputStream in = StandardConfiguration.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IllegalStateException(RESOURCE + " not found");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

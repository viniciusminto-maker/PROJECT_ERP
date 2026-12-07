package com.projecterp.ponto.db;

import java.util.function.Supplier;
import javax.sql.DataSource;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;

/*
 * Log de operações (hs_tb_01981) com o autor e o IP reais, e sem alteração depois de gravado.
 *   - enter/exit: who made the request ({login, ip}), read by the log writers (dao/log) for ds_login_api and ds_ip_api
 *     (background work inherits it from who started it; a scheduled task = "sistema").
 *   - the columns and the lock (UPDATE/DELETE/TRUNCATE refused) come from the migration db/base/V5; checkLocks only checks.
 */
public final class Audit {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(Audit.class);

    private Audit() {}

    /** {login, ip} de quem fez o pedido; herdado pelas threads que o pedido inicia (jobs) */
    private static final InheritableThreadLocal<Supplier<String[]>> ACTOR = new InheritableThreadLocal<>();

    public static void enter(Supplier<String[]> actor) {
        ACTOR.set(actor);
    }

    public static void exit() {
        ACTOR.remove();
    }

    private static String[] actor() {
        Supplier<String[]> s = ACTOR.get();
        String[] q = s == null ? null : s.get();
        return q == null ? new String[] {"sistema", null} : q;
    }

    public static String login() {
        return actor()[0];
    }

    public static String ip() {
        return actor()[1];
    }

    /**
     * The columns, triggers and the unique-NSR index come from the Flyway migration db/base/V5 (ml-7). Here only the
     * check that used to happen at creation time: a base with a repeated NSR already stored keeps going without the
     * unique-NSR lock, and /api/health shows it (A6).
     */
    static void checkLocks(DataSource pool) {
        DSLContext dsl = DSL.using(pool, SQLDialect.POSTGRES);
        if (exists(dsl, "hs_tb_01311") && !exists(dsl, "ux_01311_serie_nsr")) {
            LOG.warn("[audit] unique-NSR lock missing in this base (repeated NSR already stored)");
            com.projecterp.ponto.services.health.HealthProblems.problem(
                    "nsr " + pool.hashCode(), "trava de NSR único não criada");
        }
    }

    /** the relation (table or index) exists in the search_path: to_regclass(name) is not null */
    private static boolean exists(DSLContext dsl, String relation) {
        return dsl.select(DSL.field("to_regclass({0})", String.class, DSL.val(relation))
                                .cast(String.class))
                        .fetchOne(0)
                != null;
    }
}

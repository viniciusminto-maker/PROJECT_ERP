package com.projecterp.ponto.db;

import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/*
 * jOOQ on the master database (users, sessions, devices, caches, login attempts). The generated classes
 * (jooq.entities.master) are in the logical schema "master", rendered as the configured master schema (PG_SCHEMA_MASTER).
 * Transactions: @Transactional(transactionManager = "masterTransactionManager").
 */
@Component
public class MasterDsl {
    public static final String GENERATED_SCHEMA = "master";

    private final org.jooq.Configuration configuration;
    private volatile DSLContext dsl;

    public MasterDsl(@Qualifier("masterJooqConfiguration") org.jooq.Configuration configuration) {
        this.configuration = configuration;
    }

    /**
     * The same mapping without the Spring context, for the startup tasks that run before it exists (master migrations,
     * tokens, first admin: MasterSchemaDAO); autocommit, no Spring transaction.
     */
    public static DSLContext standalone(javax.sql.DataSource pool) {
        return DSL.using(
                pool,
                org.jooq.SQLDialect.POSTGRES,
                TenantDsl.settings(GENERATED_SCHEMA, TenantDatabases.masterSchema()));
    }

    public DSLContext dsl() {
        DSLContext d = dsl;
        if (d == null)
            dsl = d = DSL.using(
                    configuration.derive(TenantDsl.settings(GENERATED_SCHEMA, TenantDatabases.masterSchema())));
        return d;
    }
}

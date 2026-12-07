package com.projecterp.ponto.db;

import com.projecterp.ponto.security.Credentials;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jooq.DSLContext;
import org.jooq.conf.MappedSchema;
import org.jooq.conf.RenderMapping;
import org.jooq.conf.Settings;
import org.jooq.impl.DSL;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

/*
 * The one entry point of the DAOs to a tenant base (ADR-004). The generated classes (jooq.entities.tenant) are in the
 * logical schema "tenant"; here it is rendered as the schema of the AUTHENTICATED session's tenant (RenderMapping),
 * taken only from Credentials. The connection comes from the same session's pool (TenantRoutingDataSource) and joins
 * the current @Transactional.
 */
@Component
public class TenantDsl {
    /** logical schema of the generated classes (tools/jooq/ddl-para-jooq.js) */
    public static final String GENERATED_SCHEMA = "tenant";

    private final org.jooq.Configuration configuration;
    private final Map<String, DSLContext> bySchema = new ConcurrentHashMap<>();

    public TenantDsl(@Qualifier("tenantJooqConfiguration") org.jooq.Configuration configuration) {
        this.configuration = configuration;
    }

    public DSLContext dsl() {
        return forSchema(Credentials.current().schema());
    }

    /**
     * jOOQ on a configured tenant OUTSIDE its session (the master monitor, the Saturno import, the NR-1 keys, the tenant
     * creation): the tenant's own pool and its schema in place of the generated "tenant" schema. The one rule "which
     * schema" stays here, as in the hub-api JooqConfiguration.
     */
    public static DSLContext forTenant(String tenantId) {
        return forTenant(tenantId, new Settings());
    }

    /** the same, starting from extra settings (e.g. the parameter cast mode of the import) */
    public static DSLContext forTenant(String tenantId, Settings base) {
        TenantDatabases.Cfg cfg = TenantDatabases.cfg(tenantId);
        if (cfg == null) throw new IllegalArgumentException("unknown tenant");
        return DSL.using(
                TenantDatabases.pool(tenantId),
                org.jooq.SQLDialect.POSTGRES,
                base.withRenderMapping(new RenderMapping()
                        .withSchemata(
                                new MappedSchema().withInput(GENERATED_SCHEMA).withOutput(cfg.schema()))));
    }

    DSLContext forSchema(String schema) {
        return bySchema.computeIfAbsent(schema, s -> DSL.using(configuration.derive(settings(GENERATED_SCHEMA, s))));
    }

    static Settings settings(String input, String output) {
        return new Settings()
                .withRenderMapping(new RenderMapping()
                        .withSchemata(new MappedSchema().withInput(input).withOutput(output)));
    }
}

package com.projecterp.ponto.configuration;

import com.projecterp.ponto.db.MasterDataSource;
import com.projecterp.ponto.db.TenantRoutingDataSource;
import javax.sql.DataSource;
import org.jooq.SQLDialect;
import org.jooq.impl.DataSourceConnectionProvider;
import org.jooq.impl.DefaultConfiguration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.jooq.autoconfigure.ExceptionTranslatorExecuteListener;
import org.springframework.boot.jooq.autoconfigure.SpringTransactionProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/*
 * Data sources, transactions and jOOQ (ADR-004). One pool per tenant already exists (db/TenantDatabases, with the
 * Flyway migrations on first use); here they become Spring beans:
 *   - "tenantDataSource" (primary): routes every connection to the pool of the AUTHENTICATED session's tenant
 *     (Credentials); no tenant from parameters, headers or body. @Transactional (default transaction manager) binds
 *     the connection of that tenant for the whole service method;
 *   - "masterDataSource" + "masterTransactionManager": the master database (users, sessions, devices, caches, login
 *     attempts): @Transactional(transactionManager = "masterTransactionManager");
 *   - one jOOQ configuration per data source, with Spring transactions and Spring's exception translation
 *     (DuplicateKeyException...); the schema mapping per tenant is in db/TenantDsl and db/MasterDsl.
 */
@Configuration
@EnableTransactionManagement
public class DatabaseConfiguration {

    @Bean
    @Primary
    public DataSource tenantDataSource() {
        return new TenantRoutingDataSource();
    }

    @Bean
    public DataSource masterDataSource() {
        return new MasterDataSource();
    }

    @Bean
    @Primary
    public PlatformTransactionManager transactionManager(@Qualifier("tenantDataSource") DataSource tenant) {
        return new DataSourceTransactionManager(tenant);
    }

    @Bean
    public PlatformTransactionManager masterTransactionManager(@Qualifier("masterDataSource") DataSource master) {
        return new DataSourceTransactionManager(master);
    }

    @Bean
    @Primary
    public org.jooq.Configuration tenantJooqConfiguration(
            @Qualifier("tenantDataSource") DataSource tenant,
            @Qualifier("transactionManager") PlatformTransactionManager tx) {
        return jooq(tenant, tx);
    }

    @Bean
    public org.jooq.Configuration masterJooqConfiguration(
            @Qualifier("masterDataSource") DataSource master,
            @Qualifier("masterTransactionManager") PlatformTransactionManager tx) {
        return jooq(master, tx);
    }

    private static org.jooq.Configuration jooq(DataSource ds, PlatformTransactionManager tx) {
        DefaultConfiguration c = new DefaultConfiguration();
        c.set(new DataSourceConnectionProvider(new TransactionAwareDataSourceProxy(ds)));
        c.set(SQLDialect.POSTGRES);
        c.set(new SpringTransactionProvider(tx));
        c.set(ExceptionTranslatorExecuteListener.DEFAULT);
        return c;
    }
}

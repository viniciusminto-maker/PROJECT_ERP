package com.projecterp.ponto.db;

import java.sql.Connection;
import java.sql.SQLException;
import org.springframework.jdbc.datasource.AbstractDataSource;

/** The master pool as a Spring data source (created lazily, after TenantDatabases.init in Main). */
public final class MasterDataSource extends AbstractDataSource {
    @Override
    public Connection getConnection() throws SQLException {
        return TenantDatabases.masterPool().getConnection();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return TenantDatabases.masterPool().getConnection(username, password);
    }
}

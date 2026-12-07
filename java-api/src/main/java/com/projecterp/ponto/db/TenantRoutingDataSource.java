package com.projecterp.ponto.db;

import com.projecterp.ponto.security.Credentials;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.datasource.AbstractDataSource;

/**
 * Routes every connection to the pool of the AUTHENTICATED session's tenant (Credentials, filled by the security filter);
 * never a tenant from a parameter, header or body. Outside an authenticated request it fails.
 */
public final class TenantRoutingDataSource extends AbstractDataSource {
    private static DataSource target() {
        return TenantDatabases.pool(Credentials.current().tenant());
    }

    @Override
    public Connection getConnection() throws SQLException {
        return target().getConnection();
    }

    @Override
    public Connection getConnection(String username, String password) throws SQLException {
        return target().getConnection(username, password);
    }
}

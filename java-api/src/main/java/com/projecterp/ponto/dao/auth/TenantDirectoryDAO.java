package com.projecterp.ponto.dao.auth;

import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.dtos.auth.TenantInfo;
import java.util.List;
import org.springframework.stereotype.Repository;

/*
 * The configured tenants (db/TenantDatabases: the fixed ones + tenants_api in the master, re-read when unknown). No SQL
 * here: TenantDatabases is the pool wiring and keeps the directory.
 */
@Repository
public class TenantDirectoryDAO {

    /** the tenant, or null when it is not configured (or not active) */
    public TenantInfo find(String id) {
        TenantDatabases.Cfg c = TenantDatabases.cfg(id);
        return c == null ? null : new TenantInfo(c.id(), c.label());
    }

    public boolean exists(String id) {
        return id != null && TenantDatabases.cfg(id) != null;
    }

    /** every configured tenant: the fixed ones first */
    public List<TenantInfo> list() {
        return TenantDatabases.list().stream()
                .map(t -> new TenantInfo(String.valueOf(t.get("id")), String.valueOf(t.get("label"))))
                .toList();
    }
}

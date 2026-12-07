package com.projecterp.ponto.dao.tenants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.Test;

/*
 * New tenant: a configuration table copied from the template ends up with exactly the template's rows (as the old
 * pg_dump -s + INSERT ... SELECT *), even when a db/base migration already seeded it (V6 fills cad_feriados_base).
 */
class TenantProvisioningDAOTest {

    @Test
    void copyReplacesTheRowsSeededByTheMigrations() {
        List<String> sql = new ArrayList<>();
        var connection = new MockConnection(ctx -> {
            sql.add(ctx.sql());
            return new MockResult[] {
                new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult())
            };
        });
        TenantProvisioningDAO.copyRows(
                DSL.using(connection, SQLDialect.POSTGRES),
                "projecterp_acme",
                "projecterp_novo",
                "cad_feriados_base",
                List.of("id", "tipo", "uf"));
        assertEquals(2, sql.size(), sql.toString());
        assertTrue(sql.get(0).startsWith("delete from \"projecterp_novo\".\"cad_feriados_base\""), sql.get(0));
        assertTrue(
                sql.get(1).startsWith("insert into \"projecterp_novo\".\"cad_feriados_base\" (\"id\", \"tipo\", \"uf\")"),
                sql.get(1));
        assertTrue(sql.get(1).contains("from \"projecterp_acme\".\"cad_feriados_base\""), sql.get(1));
    }
}

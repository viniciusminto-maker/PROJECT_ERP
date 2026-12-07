package com.projecterp.ponto.dao.maintenance;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.db.TenantDsl;
import java.util.ArrayList;
import java.util.List;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/*
 * The log of a maintenance (hs_tb_01600) as the legacy wrote it: fl_habilitado only goes in the insert for the
 * in itinere option (its previous value); the other options leave it out and the column keeps its DEFAULT (false),
 * never NULL.
 */
class MaintenanceDaoSqlTest {
    private final List<String> sql = new ArrayList<>();
    private final TenantDsl tenant = mock(TenantDsl.class);

    @BeforeEach
    void setUp() {
        var connection = new MockConnection(ctx -> {
            sql.add(ctx.sql());
            return new MockResult[] {
                new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult())
            };
        });
        when(tenant.dsl()).thenReturn(DSL.using(connection, SQLDialect.POSTGRES));
    }

    private String logInsert() {
        return sql.stream()
                .filter(s -> s.startsWith("insert into") && s.contains("hs_tb_01600"))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void referenceLogLeavesEnabledOut() {
        new MaintenanceDAO(tenant).applyReference(1, 7, 3, "rh", List.of(10, 11));
        String s = logInsert();
        assertFalse(s.contains("fl_habilitado"), s);
        assertTrue(s.contains("ds_login_api"), s);
    }

    @Test
    void faceLogLeavesEnabledOut() {
        new MaintenanceDAO(tenant).applyFlag(MaintenanceDAO.OPTION_FACE, 7, true, "rh", List.of(10));
        assertFalse(logInsert().contains("fl_habilitado"), logInsert());
    }

    @Test
    void inItinereLogKeepsThePreviousEnabled() {
        new MaintenanceDAO(tenant).applyMinutes(MaintenanceDAO.OPTION_IN_ITINERE, 7, 30, "rh", List.of(10));
        String s = logInsert();
        assertTrue(s.contains("fl_habilitado"), s);
        assertTrue(s.contains("coalesce("), s);
    }
}

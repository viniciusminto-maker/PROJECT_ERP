package com.projecterp.ponto.dao;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dao.routines.CleanupDAO;
import com.projecterp.ponto.dao.solicitations.SolicitationsDAO;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.model.Solicitation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/*
 * jOOQ queries of the punch group rendered for PostgreSQL without a database (a mock JDBC connection answers empty
 * results), against what the ml-6 SQL wrote: the ARP recording time from clock_timestamp(), the CPF digits of the days
 * cleanup with the "C" collation, and the status of a new solicitation written by the API.
 */
class PunchGroupSqlTest {
    private final List<String> sql = new ArrayList<>();
    private final List<List<Object>> bindings = new ArrayList<>();
    private final TenantDsl tenant = mock(TenantDsl.class);

    @BeforeEach
    void setUp() {
        var connection = new MockConnection(ctx -> {
            sql.add(ctx.sql());
            bindings.add(Arrays.asList(ctx.bindings()));
            return new MockResult[] {
                new MockResult(0, DSL.using(SQLDialect.POSTGRES).newResult())
            };
        });
        when(tenant.dsl()).thenReturn(DSL.using(connection, SQLDialect.POSTGRES));
    }

    private static void rendered(Runnable query) {
        try {
            query.run();
        } catch (NullPointerException emptyAnswer) {
            // no row from the mock connection
        }
    }

    private String last() {
        return sql.get(sql.size() - 1);
    }

    @Test
    void arpRecordingTimeIsTheClockAtTheMomentNotTheTransactionStart() {
        new ArpDAO(tenant).now();
        assertTrue(last().contains("date_trunc('second', clock_timestamp())::timestamp"), last());
        assertTrue(!last().contains("current_timestamp"), last());
    }

    @Test
    void cleanupCpfDigitsUseTheCCollation() {
        var dao = new CleanupDAO(tenant);
        CleanupDAO.Item raw = CleanupDAO.ITEMS.get(0);
        // the mock answers no row: only the rendered SQL matters (the count of an empty answer is not read)
        rendered(() -> dao.count(
                raw, new CleanupDAO.Filter(false, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), 3, null)));
        assertTrue(last().contains("ds_cpf_numero\", '')) collate \"C\")"), last());
        assertTrue(last().contains("collate \"C\""), last());
        rendered(() -> dao.count(raw, new CleanupDAO.Filter(true, null, LocalDate.of(2026, 1, 31), null, List.of(5))));
        assertTrue(last().contains("collate \"C\""), last());
    }

    @Test
    void newSolicitationIsWrittenPending() {
        new SolicitationsDAO(tenant, JsonMapper.builder().build())
                .insert(
                        new Solicitation.NewSolicitation(
                                5,
                                Solicitation.Type.MISSING_PUNCH,
                                LocalDate.of(2026, 11, 20),
                                LocalDate.of(2026, 11, 20),
                                List.of("12:00"),
                                "esqueci",
                                null,
                                null),
                        null);
        assertTrue(last().contains("\"ds_status\""), last());
        assertTrue(bindings.get(bindings.size() - 1).contains("PENDENTE"), bindings.toString());
        assertTrue(bindings.get(bindings.size() - 1).contains("MARCACAO"), bindings.toString());
    }
}

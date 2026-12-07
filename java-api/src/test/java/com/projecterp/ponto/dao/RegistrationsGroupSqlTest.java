package com.projecterp.ponto.dao;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.classhours.ClassHoursDAO;
import com.projecterp.ponto.dao.events.EventsDAO;
import com.projecterp.ponto.dao.locations.LocationsDAO;
import com.projecterp.ponto.dao.messages.MessagesDAO;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/*
 * The jOOQ queries of class hours, events, messages and locations rendered for PostgreSQL without a database (a mock
 * JDBC connection answers empty results): the SQL must render and keep the rules of the legacy strings (lateral
 * position of a punch, outside-every-fence count, CPF key with the "C" collation, renumbering of the classes).
 */
class RegistrationsGroupSqlTest {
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

    private String last() {
        return sql.get(sql.size() - 1);
    }

    @Test
    void locationQueries() {
        var dao = new LocationsDAO(tenant);
        dao.employees(new LocationsDAO.ListFilter(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), List.of(1, 2), "JOAO", 1, 3, true));
        String s = last();
        assertTrue(s.contains("lateral"), s);
        assertTrue(s.contains("filter (where"), s);
        assertTrue(s.contains("asin"), s);
        assertTrue(s.contains("translate(upper("), s);
        assertTrue(s.contains("collate \"C\""), s);
        assertTrue(s.contains("fetch next"), s);
        dao.employees(new LocationsDAO.ListFilter(
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), null, "1001", null, null, false));
        assertTrue(last().contains("cast("), last());
        dao.personPoints(5, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        dao.signatures(5, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        dao.deactivateFences(5, null, "rh");
    }

    @Test
    void classHourQueries() {
        var dao = new ClassHoursDAO(tenant);
        dao.list();
        dao.teachers(1, Set.of(1));
        assertTrue(last().contains("array_agg(distinct"), last());
        assertTrue(last().contains("isodow"), last());
        dao.reorderDay(5, LocalDate.of(2030, 3, 4));
        assertTrue(last().contains("row_number() over"), last());
        assertTrue(last().startsWith("update"), last());
        dao.deletePeriod(5, LocalDate.of(2030, 3, 1), LocalDate.of(2030, 3, 31), null);
    }

    @Test
    void eventQueries() {
        var dao = new EventsDAO(tenant);
        dao.list();
        assertTrue(last().contains("lateral"), last());
        dao.parameterUsing(9);
        String s = last();
        assertTrue(s.contains("fk_hn_01120"), s);
        assertTrue(!s.contains("fk_tdhex_hs_tb_01190") && !s.contains("\"fk_id_01030\" ="), s);
    }

    @Test
    void messageQueries() {
        var dao = new MessagesDAO(tenant);
        dao.activeForApp(5, "12345678901");
        String s = last();
        assertTrue(s.contains("regexp_replace"), s);
        assertTrue(s.contains("collate \"C\""), s);
        dao.markRead(1);
        assertTrue(last().contains("case when"), last());
    }
}

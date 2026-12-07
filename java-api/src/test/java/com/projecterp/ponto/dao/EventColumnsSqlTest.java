package com.projecterp.ponto.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.events.EventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Result;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jooq.tools.jdbc.MockConnection;
import org.jooq.tools.jdbc.MockResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/*
 * As the legacy, the event copy of the parameter wizard and the "event used in a parameter" check take the columns
 * that exist in the tenant's table (information_schema), also one the generated model does not know.
 */
class EventColumnsSqlTest {
    private static final DSLContext PG = DSL.using(SQLDialect.POSTGRES);
    private final List<String> sql = new ArrayList<>();
    private final TenantDsl tenant = mock(TenantDsl.class);
    private List<String> catalog = List.of();

    @BeforeEach
    void setUp() {
        var connection = new MockConnection(ctx -> {
            sql.add(ctx.sql());
            if (ctx.sql().contains("information_schema")) {
                Field<String> n = DSL.field(DSL.name("column_name"), SQLDataType.VARCHAR);
                Result<Record1<String>> r = PG.newResult(n);
                for (String c : catalog) {
                    Record1<String> x = PG.newRecord(n);
                    x.value1(c);
                    r.add(x);
                }
                return new MockResult[] {new MockResult(r.size(), r)};
            }
            Field<Integer> id = DSL.field(DSL.name("pk_id_01100"), SQLDataType.INTEGER);
            Result<Record1<Integer>> r = PG.newResult(id);
            Record1<Integer> x = PG.newRecord(id);
            x.value1(99);
            r.add(x);
            return new MockResult[] {new MockResult(1, r)};
        });
        when(tenant.dsl()).thenReturn(DSL.using(connection, SQLDialect.POSTGRES));
    }

    private String insert() {
        return sql.stream().filter(s -> s.startsWith("insert")).findFirst().orElseThrow();
    }

    @Test
    void copyTakesTheRealColumnsOfTheTable() {
        catalog = List.of("pk_id_01100", "cd_cod_01100", "ds_desc_01100", "nr_fto_01100", "dt_cric_01100", "ck_extra");
        int id = new RegistrationEventsDAO(tenant).copyEvent(5, "HORA EXTRA 60%", 77, new BigDecimal("1.6"));
        assertEquals(99, id);
        String s = insert();
        assertTrue(s.contains("\"ck_extra\""), s);
        assertFalse(s.contains("(\"pk_id_01100\""), s);
        assertTrue(s.contains("current_timestamp") || s.contains("localtimestamp"), s);
    }

    @Test
    void copyFallsBackToTheGeneratedColumns() {
        catalog = List.of();
        new RegistrationEventsDAO(tenant).copyEvent(5, "HORA EXTRA 60%", 77, new BigDecimal("1.6"));
        assertTrue(insert().contains("ds_desc_01100"), insert());
    }

    @Test
    void parameterCheckUsesTheRealEventColumns() {
        catalog = List.of("pk_id_01120", "fk_id_01030", "fk_tdhex_hs_tb_01190", "fk_evento_novo", "cd_cod_01120");
        new EventsDAO(tenant).parameterUsing(7);
        String s = sql.get(sql.size() - 1);
        assertTrue(s.contains("fk_evento_novo"), s);
        assertFalse(s.contains("fk_tdhex_hs_tb_01190\" as int"), s);
        assertFalse(s.contains("\"fk_id_01030\" ="), s);
    }
}

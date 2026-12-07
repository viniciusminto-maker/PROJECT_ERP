package com.projecterp.ponto.dao.calculation;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.security.Credentials;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.QueryPart;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * The ONE calculation engine of the tenant base for the jOOQ modules (the plpgsql procedures of the Saturno):
 *   align     = calculo_001 (opens the day, schedule, activity, rollover)
 *   compute   = apontamento_calculo (hours and events)
 *   recalculate = both, keeping the allowances
 *   importRaw = calculo_010 (raw punches) and the cleanup of the double-bond copies
 * The open-source jOOQ has no CALL statement and the procedures are not generated (DDLDatabase without plpgsql), so the
 * CALLs are the only jOOQ templates of the API: a fixed "call <routine>(...)" with bound values, all in this class.
 * The transaction is the caller's.
 */
@Repository
@RequiredArgsConstructor
public class CalculationRoutinesDAO {
    public static final String ALIGN = "calculo_001";
    public static final String COMPUTE = "apontamento_calculo";
    public static final String IMPORT_RAW = "calculo_010";

    /** apontamento_calculo: the first argument (Saturno user) and the mode the API always used */
    private static final int ENGINE_USER = 1;

    private static final String COMPUTE_MODE = "A";

    /** a routine once found in a schema stays (same cache as before) */
    private static final Map<String, Boolean> FOUND = new ConcurrentHashMap<>();

    private final TenantDsl tenant;

    /** what the timesheet asks calculo_001 to clean (0 = nothing) */
    public record AlignCleanup(int included, int schedule, int activity, int rollover, int parameter) {
        public static final AlignCleanup NONE = new AlignCleanup(0, 0, 0, 0, 0);
    }

    /** the routine already exists in the tenant schema? (cached once found) */
    public boolean routineExists(String routine) {
        String key = Credentials.current().schema() + "/" + routine;
        if (Boolean.TRUE.equals(FOUND.get(key))) return true;
        var proc = table(name("pg_catalog", "pg_proc"));
        var ns = table(name("pg_catalog", "pg_namespace"));
        boolean ok = tenant.dsl()
                .fetchExists(DSL.selectOne()
                        .from(proc)
                        .join(ns)
                        .on(field(name("pg_namespace", "oid")).eq(field(name("pg_proc", "pronamespace"))))
                        .where(field(name("pg_proc", "proname"), String.class).eq(routine))
                        .and(field(name("pg_namespace", "nspname"), String.class)
                                .eq(DSL.currentSchema())));
        if (ok) FOUND.put(key, true);
        return ok;
    }

    /** align and compute both exist (full engine) */
    public boolean engineAvailable() {
        return routineExists(ALIGN) && routineExists(COMPUTE);
    }

    /** imports the raw punches (calculo_010) and drops the double-bond copies (series WEB/APK/RP) */
    public void importRaw(int employeeId, LocalDateTime begin, LocalDateTime end) {
        if (!routineExists(IMPORT_RAW)) return;
        DSLContext dsl = tenant.dsl();
        Long before = dsl.select(coalesce(max(HS_TB_01310.PK_ID_01310), inline(0L)))
                .from(HS_TB_01310)
                .fetchOne(0, Long.class);
        call(dsl, IMPORT_RAW, val(employeeId), val(begin), val(end));
        var t = HS_TB_01310.as("t");
        var o = HS_TB_01310.as("o");
        dsl.deleteFrom(t)
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.PK_ID_01310.gt(before))
                .and(t.NM_SER_01310.in("WEB", "APK").or(t.NM_SER_01310.like("RP%")))
                .andExists(DSL.selectOne()
                        .from(o)
                        .where(o.NM_SER_01310.eq(t.NM_SER_01310))
                        .and(o.NM_NSR_01310.eq(t.NM_NSR_01310))
                        .and(o.FK_FUNC_01170.ne(t.FK_FUNC_01170))
                        .and(o.PK_ID_01310.le(before)))
                .execute();
    }

    /** calculo_001 in the period; a base with the old routine (without "parameter") gets the 7-argument call */
    public void align(int employeeId, LocalDateTime begin, LocalDateTime end, AlignCleanup clean) {
        DSLContext dsl = tenant.dsl();
        AlignCleanup c = clean == null ? AlignCleanup.NONE : clean;
        try {
            call(
                    dsl,
                    ALIGN,
                    val(employeeId),
                    val(begin),
                    val(end),
                    val(c.included()),
                    val(c.schedule()),
                    val(c.activity()),
                    val(c.rollover()),
                    val(c.parameter()));
        } catch (DataAccessException e) {
            String m = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
            if (!m.contains("does not exist") && !m.contains("não existe")) throw e;
            call(
                    dsl,
                    ALIGN,
                    val(employeeId),
                    val(begin),
                    val(end),
                    val(c.included()),
                    val(c.schedule()),
                    val(c.activity()),
                    val(c.rollover()));
        }
    }

    public void align(int employeeId, LocalDateTime begin, LocalDateTime end) {
        align(employeeId, begin, end, AlignCleanup.NONE);
    }

    /** apontamento_calculo in the period (keepAllowances = does not delete the allowances already posted) */
    public void compute(int employeeId, LocalDateTime begin, LocalDateTime end, boolean keepAllowances) {
        call(
                tenant.dsl(),
                COMPUTE,
                inline(ENGINE_USER),
                val(employeeId),
                val(begin),
                val(end),
                val(keepAllowances),
                inline(COMPUTE_MODE));
    }

    /** align + compute in the same period, keeping the allowances */
    public void recalculate(int employeeId, LocalDateTime begin, LocalDateTime end) {
        align(employeeId, begin, end);
        compute(employeeId, begin, end, true);
    }

    private static void call(DSLContext dsl, String routine, Field<?>... args) {
        dsl.query("call {0}({1})", name(routine), DSL.list(List.<QueryPart>of(args)))
                .execute();
    }
}

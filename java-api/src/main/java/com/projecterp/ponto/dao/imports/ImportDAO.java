package com.projecterp.ponto.dao.imports;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static org.jooq.impl.DSL.arrayGet;
import static org.jooq.impl.DSL.cardinality;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentSchema;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.imports.ImportDefaultsDTO;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.conf.ParamCastMode;
import org.jooq.conf.Settings;
import org.springframework.stereotype.Repository;

/*
 * The target tenant of the Saturno import (master only). The tenant is CHOSEN by the master in the request (it is not
 * the session's tenant), so this DAO opens its own jOOQ context on that tenant's pool and schema (TenantDatabases, only
 * tenants registered in tenants_api / the fixed ones) and runs the whole import in ONE transaction of that pool: a
 * simulation rolls it back at the end, an error leaves nothing written. The rows come from another database with the
 * same Saturno tables, so the insert copies the columns that exist in the target by name (information_schema and the
 * foreign keys of pg_constraint, read with jOOQ names; no SQL in strings).
 */
@Repository
@RequiredArgsConstructor
public class ImportDAO {
    /** the target tables whose columns the import reads */
    public static final List<String> TARGET_TABLES = List.of(
            "hs_tb_01050", "hs_tb_01060", "hs_tb_01150", "hs_tb_01160", "hs_tb_01140", "hs_tb_01170", "hs_tb_01175");

    /** a tenant registered in the API (tenants_api or a fixed one)? */
    public boolean exists(String tenant) {
        return tenant != null && !tenant.isEmpty() && TenantDatabases.cfg(tenant) != null;
    }

    /** parameters and schedules not deleted of the tenant, by code */
    public ImportDefaultsDTO defaults(String tenant) {
        DSLContext dsl = dsl(tenant);
        var p = HS_TB_01120;
        var h = HS_TB_01140;
        return new ImportDefaultsDTO(
                dsl.select(p.CD_COD_01120, p.DS_DESC_01120)
                        .from(p)
                        .where(coalesce(p.CK_EXCL_01120, inline(false)).isFalse())
                        .orderBy(p.CD_COD_01120)
                        .fetch(r -> new ImportDefaultsDTO.Option(r.value1(), r.value2())),
                dsl.select(h.CD_CODIGO, h.DS_DESCRICAO)
                        .from(h)
                        .where(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                        .orderBy(h.CD_CODIGO)
                        .fetch(r -> new ImportDefaultsDTO.Option(r.value1(), r.value2())));
    }

    /** thrown inside the transaction to roll a simulation back while keeping its result */
    private static final class Simulated extends RuntimeException {
        private final transient Object result;

        Simulated(Object result) {
            super(null, null, false, false);
            this.result = result;
        }
    }

    /** runs the work in one transaction of the tenant; simulate = rolls back at the end and returns the result */
    @SuppressWarnings("unchecked")
    public <T> T inTransaction(String tenant, boolean simulate, Function<Target, T> work) {
        try {
            return dsl(tenant).transactionResult(cfg -> {
                T result = work.apply(new Target(cfg.dsl()));
                if (simulate) throw new Simulated(result);
                return result;
            });
        } catch (Simulated s) {
            return (T) s.result;
        }
    }

    private DSLContext dsl(String tenant) {
        // copied values go as the old JSON did (untyped text, the pool has stringtype=unspecified)
        return TenantDsl.forTenant(tenant, new Settings().withParamCastMode(ParamCastMode.NEVER));
    }

    /**
     * The operations of the import on the target tenant, inside its transaction. The import is a generic copier (table and
     * column names are data), so every name that reaches the SQL goes through an explicit ALLOWLIST first: the table must be
     * one of TARGET_TABLES, each column must exist in that table (read from the target's own catalog), and a referenced
     * table/column must be the target of a real foreign key of the target schema. Anything else is refused before any SQL.
     */
    public static final class Target {
        private final DSLContext dsl;
        /** table -> its columns (the target catalog, read once) */
        private Map<String, java.util.Set<String>> knownColumns;
        /** "schema.table.column" referenced by a foreign key of the target schema (read once) */
        private java.util.Set<String> knownReferences;

        Target(DSLContext dsl) {
            this.dsl = dsl;
        }

        /** a column of a target table: name, identity, data type */
        public record Column(String table, String name, boolean identity, String type) {}

        /** a single-column foreign key: table.column -> schema.table.column */
        public record ForeignKey(String table, String column, String refSchema, String refTable, String refColumn) {}

        public record Company(Integer id, String cnpj, String name, Integer code) {}

        public record Described(Integer id, String description, Integer companyId) {}

        public record Schedule(Integer id, Integer code) {}

        public record Employee(String badge, String cpf) {}

        public Integer parameterId(int code) {
            var p = HS_TB_01120;
            return dsl.select(p.PK_ID_01120)
                    .from(p)
                    .where(p.CD_COD_01120.eq(code))
                    .and(coalesce(p.CK_EXCL_01120, inline(false)).isFalse())
                    .fetchOne(p.PK_ID_01120);
        }

        public Integer scheduleId(int code) {
            var h = HS_TB_01140;
            return dsl.select(h.PK_ID_01140)
                    .from(h)
                    .where(h.CD_CODIGO.eq(code))
                    .and(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                    .fetchOne(h.PK_ID_01140);
        }

        /** refuses a table outside TARGET_TABLES or a column the table does not have */
        void checkColumns(String table, java.util.Collection<String> columns) {
            if (!TARGET_TABLES.contains(table))
                throw new IllegalArgumentException("table not allowed in the import: " + table);
            java.util.Set<String> known = columnsByTable().getOrDefault(table, java.util.Set.of());
            for (String c : columns)
                if (!known.contains(c))
                    throw new IllegalArgumentException("column not allowed in the import: " + table + "." + c);
        }

        /** a referenced column: of an allowed target table (schema null) or the target of a real foreign key */
        void checkReference(String schema, String table, String column) {
            if (schema == null) {
                checkColumns(table, List.of(column));
                return;
            }
            if (knownReferences == null) {
                java.util.Set<String> refs = new java.util.HashSet<>();
                for (ForeignKey fk : foreignKeys())
                    refs.add(fk.refSchema() + "." + fk.refTable() + "." + fk.refColumn());
                knownReferences = refs;
            }
            if (!knownReferences.contains(schema + "." + table + "." + column))
                throw new IllegalArgumentException(
                        "reference not allowed in the import: " + schema + "." + table + "." + column);
        }

        private Map<String, java.util.Set<String>> columnsByTable() {
            if (knownColumns == null) {
                Map<String, java.util.Set<String>> m = new java.util.HashMap<>();
                for (Column c : columns())
                    m.computeIfAbsent(c.table(), k -> new java.util.HashSet<>()).add(c.name());
                knownColumns = m;
            }
            return knownColumns;
        }

        /** the columns of the target tables in the tenant schema */
        public List<Column> columns() {
            Table<?> c = table(name("information_schema", "columns"));
            Field<String> t = field(name("columns", "table_name"), String.class);
            Field<String> n = field(name("columns", "column_name"), String.class);
            Field<String> i = field(name("columns", "is_identity"), String.class);
            Field<String> type = field(name("columns", "data_type"), String.class);
            return dsl.select(t, n, i, type)
                    .from(c)
                    .where(field(name("columns", "table_schema"), String.class).eq(currentSchema()))
                    .and(t.in(TARGET_TABLES))
                    .orderBy(field(name("columns", "ordinal_position")))
                    .fetch(r -> new Column(r.value1(), r.value2(), "YES".equals(r.value3()), r.value4()));
        }

        /** the single-column foreign keys of the tables of the tenant schema */
        public List<ForeignKey> foreignKeys() {
            Table<?> con = table(name("pg_catalog", "pg_constraint")).as("con");
            Table<?> cls = table(name("pg_catalog", "pg_class")).as("cls");
            Table<?> rcls = table(name("pg_catalog", "pg_class")).as("rcls");
            Table<?> rns = table(name("pg_catalog", "pg_namespace")).as("rns");
            Table<?> ns = table(name("pg_catalog", "pg_namespace")).as("ns");
            Table<?> a = table(name("pg_catalog", "pg_attribute")).as("a");
            Table<?> ra = table(name("pg_catalog", "pg_attribute")).as("ra");
            Field<Object> conrelid = field(name("con", "conrelid"));
            Field<Object> confrelid = field(name("con", "confrelid"));
            Field<Short[]> conkey = field(name("con", "conkey"), Short[].class);
            Field<Short[]> confkey = field(name("con", "confkey"), Short[].class);
            return dsl.select(
                            field(name("cls", "relname"), String.class),
                            field(name("a", "attname"), String.class),
                            field(name("rns", "nspname"), String.class),
                            field(name("rcls", "relname"), String.class),
                            field(name("ra", "attname"), String.class))
                    .from(con)
                    .join(cls)
                    .on(field(name("cls", "oid")).eq(conrelid))
                    .join(ns)
                    .on(field(name("ns", "oid")).eq(field(name("con", "connamespace"))))
                    .join(rcls)
                    .on(field(name("rcls", "oid")).eq(confrelid))
                    .join(rns)
                    .on(field(name("rns", "oid")).eq(field(name("rcls", "relnamespace"))))
                    .join(a)
                    .on(field(name("a", "attrelid")).eq(conrelid))
                    .and(field(name("a", "attnum"), Short.class).eq(arrayGet(conkey, 1)))
                    .join(ra)
                    .on(field(name("ra", "attrelid")).eq(confrelid))
                    .and(field(name("ra", "attnum"), Short.class).eq(arrayGet(confkey, 1)))
                    .where(field(name("con", "contype"), String.class).eq("f"))
                    .and(field(name("ns", "nspname"), String.class).eq(currentSchema()))
                    .and(cardinality(conkey).eq(1))
                    .fetch(r -> new ForeignKey(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
        }

        /** the values (as text) of a referenced column; schema null = the tenant schema (search path) */
        public List<String> referenceValues(String schema, String table, String column) {
            checkReference(schema, table, column);
            return dsl.select(field(name(column)).cast(String.class))
                    .from(table(schema == null ? name(table) : name(schema, table)))
                    .fetch(0, String.class);
        }

        /** the smallest value of a referenced column (the Saturno user of the rows) */
        public Object firstValue(String schema, String table, String column) {
            checkReference(schema, table, column);
            return dsl.select(min(field(name(column))))
                    .from(table(name(schema, table)))
                    .fetchOne(0);
        }

        /** inserts the columns given; with an identity column returns the generated id */
        public Object insert(String table, Map<String, Object> values, String identity) {
            checkColumns(table, values.keySet());
            if (identity != null) checkColumns(table, List.of(identity));
            Map<Field<?>, Object> set = new LinkedHashMap<>();
            values.forEach((c, v) -> set.put(field(name(c)), v));
            Table<?> t = table(name(table));
            if (identity == null) {
                dsl.insertInto(t).set(set).execute();
                return null;
            }
            return dsl.insertInto(t)
                    .set(set)
                    .returningResult(field(name(identity)))
                    .fetchOne(0);
        }

        /** companies not deleted */
        public List<Company> companies() {
            var e = HS_TB_01050;
            return dsl.select(e.PK_ID_TB_01050, e.DS_CNPJ_TB_01050, e.DS_RZ_TB_01050, e.CD_COD_TB_01050)
                    .from(e)
                    .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                    .fetch(r -> new Company(r.value1(), r.value2(), r.value3(), r.value4()));
        }

        public int maxCompanyCode() {
            Integer m = dsl.select(coalesce(max(HS_TB_01050.CD_COD_TB_01050), inline(0)))
                    .from(HS_TB_01050)
                    .fetchOne(0, Integer.class);
            return m == null ? 0 : m;
        }

        /** rows not deleted of a table described by text (departments, cost centers, jobs) */
        public List<Described> described(String table, String pk, String description, String company, String deleted) {
            checkColumns(
                    table,
                    company == null ? List.of(pk, description, deleted) : List.of(pk, description, company, deleted));
            Field<Integer> companyField =
                    company == null ? inline((Integer) null) : field(name(company), Integer.class);
            return dsl.select(field(name(pk), Integer.class), field(name(description), String.class), companyField)
                    .from(table(name(table)))
                    .where(coalesce(field(name(deleted), Boolean.class), inline(false))
                            .isFalse())
                    .fetch(r -> new Described(r.value1(), r.value2(), r.value3()));
        }

        public List<Schedule> schedules() {
            var h = HS_TB_01140;
            return dsl.select(h.PK_ID_01140, h.CD_CODIGO)
                    .from(h)
                    .where(coalesce(h.CK_EXCLUIDO, inline(false)).isFalse())
                    .fetch(r -> new Schedule(r.value1(), r.value2()));
        }

        /** employees not deleted: badge as text and the CPF digits of their document */
        public List<Employee> employees() {
            var p = HS_TB_01170;
            var d = HS_TB_01175;
            return dsl.select(p.NM_CODCH_HS_TB_01170, d.DS_CPF_NUMERO)
                    .from(p)
                    .leftJoin(d)
                    .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                    .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                    .fetch(r -> new Employee(String.valueOf(r.value1()), r.value2()));
        }
    }
}

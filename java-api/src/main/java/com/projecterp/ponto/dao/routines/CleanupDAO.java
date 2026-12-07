package com.projecterp.ponto.dao.routines;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01320;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01321;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01322;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01323;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01900;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01982;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.LOC_BATIDAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.table;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * Routines -> day cleanup: counts and deletes, per item, the rows of a period (or the rows before the admission) of the
 * chosen company/employees. Same filters as before, typed with the generated tables. The transaction (all or nothing) is
 * the service's.
 */
@Repository
@RequiredArgsConstructor
public class CleanupDAO {
    private final TenantDsl tenant;

    /** an item: key (also the old item name), label of the screen, table, date column and employee column */
    public record Item(String key, String label, Table<?> table, Field<LocalDateTime> date, Field<Integer> employee) {
        boolean raw() {
            return table == HS_TB_01311;
        }
    }

    /** the items in the order they are deleted (raw punches first, as before) */
    public static final List<Item> ITEMS = List.of(
            new Item("brutas", "Marcações brutas (relógio/AFD/app)", HS_TB_01311, HS_TB_01311.DT_MARC_TB_01311, null),
            new Item(
                    "marcacoes",
                    "Marcações e abertura do dia",
                    HS_TB_01310,
                    coalesce(HS_TB_01310.DT_DATA_01310, HS_TB_01310.DT_DTM_01310),
                    HS_TB_01310.FK_FUNC_01170),
            new Item(
                    "eventos",
                    "Eventos calculados",
                    HS_TB_01320,
                    HS_TB_01320.DT_MARC_TB_01320,
                    HS_TB_01320.FK_FUNC_TB_01320),
            new Item("abonos", "Abonos", HS_TB_01321, HS_TB_01321.DT_MARC_TB_01321, HS_TB_01321.FK_FUNC_TB_01321),
            new Item(
                    "lancamentos",
                    "Lançamentos manuais",
                    HS_TB_01322,
                    HS_TB_01322.DT_DATA_TB_01322,
                    HS_TB_01322.FK_FUNC_TB_01322),
            new Item(
                    "banco",
                    "Banco de horas (transferências)",
                    HS_TB_01323,
                    HS_TB_01323.DT_DATA_TB_01323,
                    HS_TB_01323.FK_ID_TB_01170),
            new Item(
                    "resumo",
                    "Resumo do fechamento",
                    HS_TB_01900,
                    HS_TB_01900.DT_FECHA_TB_01900,
                    HS_TB_01900.FK_ID_TB_01170),
            new Item(
                    "locais",
                    "Locais das batidas",
                    LOC_BATIDAS_API,
                    LOC_BATIDAS_API.DT_MARC,
                    LOC_BATIDAS_API.FK_PESSOA));

    /** what to clean: by days (from may be null = since always; until included) or before the admission */
    public record Filter(
            boolean beforeAdmission,
            LocalDate from,
            LocalDate until,
            Integer companyId,
            Collection<Integer> employeeIds) {}

    /** the item tables that exist in the tenant schema */
    public Set<String> existingTables() {
        var t = table(name("information_schema", "tables"));
        return new HashSet<>(tenant.dsl()
                .select(field(name("tables", "table_name"), String.class))
                .from(t)
                .where(field(name("tables", "table_schema"), String.class).eq(DSL.currentSchema()))
                .fetch(0, String.class));
    }

    public int count(Item it, Filter f) {
        return tenant.dsl().fetchCount(it.table(), condition(it, f));
    }

    /** the change log of the punches that will be deleted (hs_tb_01982 points to hs_tb_01310) */
    public void deletePunchLinks(Item it, Filter f) {
        tenant.dsl()
                .deleteFrom(HS_TB_01982)
                .where(HS_TB_01982.FK_ID_TB_01310.in(
                        select(HS_TB_01310.PK_ID_01310).from(HS_TB_01310).where(condition(it, f))))
                .execute();
    }

    public int delete(Item it, Filter f) {
        return tenant.dsl().deleteFrom(it.table()).where(condition(it, f)).execute();
    }

    /* ------------------------------------------------------------------ filters */

    private static Condition condition(Item it, Filter f) {
        return f.beforeAdmission() ? beforeAdmission(it, f) : byDays(it, f);
    }

    /** the employees of the company and of the list (both optional) */
    private static Condition who(Field<Integer> employee, Filter f) {
        var p = HS_TB_01170;
        return employee.in(select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(f.companyId() == null ? noCondition() : p.FK_EMPR_HS_TB_01170.eq(f.companyId()))
                .and(f.employeeIds() == null ? noCondition() : p.PK_ID_HS_TB_01170.in(f.employeeIds())));
    }

    private static Condition byDays(Item it, Filter f) {
        Condition date = (f.from() == null
                        ? noCondition()
                        : it.date().ge(f.from().atStartOfDay()))
                .and(it.date().lt(f.until().plusDays(1).atStartOfDay()));
        boolean everyone = f.companyId() == null && f.employeeIds() == null;
        if (everyone) return date;
        if (!it.raw()) return date.and(who(it.employee(), f));
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        var r = HS_TB_01311;
        return date.and(r.NM_PIS_TB_01311
                .in(select(p.NM_PIS_HS_TB_01170)
                        .from(p)
                        .where(who(p.PK_ID_HS_TB_01170, f))
                        .and(p.NM_PIS_HS_TB_01170.isNotNull()))
                .or(r.CPF.in(select(digits(d.DS_CPF_NUMERO)).from(d).where(who(d.FK_ID_TB_01170, f)))));
    }

    private static Condition beforeAdmission(Item it, Filter f) {
        var a = HS_TB_01170.as("a");
        if (!it.raw()) {
            Field<LocalDateTime> admission = field(select(DSL.trunc(a.DT_ADMS_HS_TB_01170, DatePart.DAY))
                    .from(a)
                    .where(a.PK_ID_HS_TB_01170.eq(it.employee())));
            return who(it.employee(), f).and(it.date().lt(admission));
        }
        var r = HS_TB_01311;
        var q = HS_TB_01170.as("q");
        var d = HS_TB_01175.as("d");
        var ad = HS_TB_01175.as("ad");
        Condition notDeleted = coalesce(a.CK_EXCL_01170, inline(false)).isFalse();
        Field<LocalDateTime> admissionByPis = field(select(DSL.trunc(min(a.DT_ADMS_HS_TB_01170), DatePart.DAY))
                .from(a)
                .where(a.NM_PIS_HS_TB_01170.eq(r.NM_PIS_TB_01311))
                .and(notDeleted));
        Field<LocalDateTime> admissionByCpf = field(select(DSL.trunc(min(a.DT_ADMS_HS_TB_01170), DatePart.DAY))
                .from(a)
                .join(ad)
                .on(ad.FK_ID_TB_01170.eq(a.PK_ID_HS_TB_01170))
                .where(digits(ad.DS_CPF_NUMERO).eq(r.CPF))
                .and(notDeleted));
        Condition byPis = r.NM_PIS_TB_01311
                .isNotNull()
                .andExists(selectOne()
                        .from(q)
                        .where(q.NM_PIS_HS_TB_01170.eq(r.NM_PIS_TB_01311))
                        .and(who(q.PK_ID_HS_TB_01170, f)))
                .and(it.date().lt(admissionByPis));
        Condition byCpf = r.NM_PIS_TB_01311
                .isNull()
                .and(r.CPF.isNotNull())
                .andExists(selectOne()
                        .from(d)
                        .where(digits(d.DS_CPF_NUMERO).eq(r.CPF))
                        .and(who(d.FK_ID_TB_01170, f)))
                .and(it.date().lt(admissionByCpf));
        return byPis.or(byCpf);
    }

    /**
     * the CPF with digits only, with the "C" collation as before: ds_cpf_numero is case-insensitive (ci_as, not
     * deterministic) and PostgreSQL refuses a regular expression on it
     */
    private static Field<String> digits(Field<String> cpf) {
        return PersonConditions.cpfDigits(cpf);
    }
}

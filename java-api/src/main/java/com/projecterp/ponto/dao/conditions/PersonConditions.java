package com.projecterp.ponto.dao.conditions;

import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.jooq.entities.tenant.tables.HsTb_01170;
import java.util.Collection;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;

/*
 * The person filters that were repeated in ~35 SQL strings (review #7, item 11), in one place for the jOOQ DAOs.
 * companyScope is THE rule between companies: a wrong copy becomes a data leak, so every DAO uses this one.
 */
public final class PersonConditions {
    private PersonConditions() {}

    /** the person id as text, the way faces/legacy tables keep it (fk_id_hs_tb_01170 varchar) */
    public static Field<String> personKey(Field<Integer> id) {
        return id.cast(SQLDataType.VARCHAR(50));
    }

    /** not deleted and not dismissed: COALESCE(ck_excl,false)=false AND COALESCE(ck_desl,false)=false */
    public static Condition activePerson(HsTb_01170 p) {
        return coalesce(p.CK_EXCL_01170, inline(false))
                .isFalse()
                .and(coalesce(p.CK_DESL_01170, inline(false)).isFalse());
    }

    /** the caller's companies; null = every company of the tenant */
    public static Condition companyScope(HsTb_01170 p, Collection<Integer> companyIds) {
        return companyIds == null ? DSL.noCondition() : p.FK_EMPR_HS_TB_01170.in(companyIds);
    }

    /*
     * CPF digits of a stored value: regexp_replace(COALESCE(col,'') COLLATE "C", '\D', '', 'g') (review #7, item 11; the
     * "C" collation because the Saturno columns are case-insensitive and regexp refuses a nondeterministic collation).
     */
    public static Field<String> cpfDigits(Field<String> column) {
        return DSL.regexpReplaceAll(
                coalesce(column, inline("")).collate(DSL.collation(DSL.quotedName("C"))), "\\D", "");
    }

    /** the identification key: the last 11 CPF digits (a 12-digit double-link number keeps its CPF part) */
    public static Field<String> cpfKey(Field<String> column) {
        return DSL.right(cpfDigits(column), 11);
    }
}

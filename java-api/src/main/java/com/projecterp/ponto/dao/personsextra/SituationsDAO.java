package com.projecterp.ponto.dao.personsextra;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01171;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.springframework.stereotype.Repository;

/*
 * Vacation, leaves and dismissal of a person (hs_tb_01171) in the session's tenant; the dismissal flag of the person
 * (hs_tb_01170.ck_desl_01170). A situation is never deleted: it is marked as excluded. jOOQ only; the transaction is
 * the service's (also used by the general maintenance, in the same transaction).
 */
@Repository
@RequiredArgsConstructor
public class SituationsDAO {
    /** the stored situation of a dismissal */
    public static final String DISMISSED = "Desligado";

    /** hs_tb_01171.fk_idu_tb_01300: Saturno user (no API users there); 1, as before */
    private static final int SATURNO_USER = 1;

    private final TenantDsl tenant;

    /** the person as the situation rules need: admission, name and the open period start of the company */
    public record SituationPersonRow(LocalDateTime admission, String name, LocalDateTime openPeriodStart) {}

    /** a situation: type, start (null for a dismissal) and end; the open period start when asked */
    public record SituationRow(String type, LocalDateTime start, LocalDateTime end, LocalDateTime openPeriodStart) {}

    /** a situation of the list */
    public record SituationListRow(
            Integer id,
            String type,
            LocalDateTime start,
            LocalDateTime end,
            Integer justificationId,
            String justification,
            String notes) {}

    private static Condition notExcluded() {
        return coalesce(HS_TB_01171.CK_EXCL_01171, inline(false)).isFalse();
    }

    public SituationPersonRow person(int personId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DT_ADMS_HS_TB_01170, p.DS_NOME_HS_TB_01170, HS_TB_01050.DT_FCH_INI_TB_01050)
                .from(p)
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new SituationPersonRow(r.value1(), r.value2(), r.value3()));
    }

    /** the name of a person; null when there is none */
    public String personName(int personId) {
        return tenant.dsl()
                .select(HS_TB_01170.DS_NOME_HS_TB_01170)
                .from(HS_TB_01170)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(HS_TB_01170.DS_NOME_HS_TB_01170);
    }

    /** another situation (not a dismissal) of the person that overlaps the period; null when there is none */
    public SituationRow clash(int personId, LocalDate start, LocalDate end, int excludeId) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .select(s.DS_SITAC_TB_01171, s.CD_HDE_TB_01171, s.CD_HATE_TB_01171)
                .from(s)
                .where(s.FK_FUNC_TB_01171.eq(personId))
                .and(notExcluded())
                .and(s.DS_SITAC_TB_01171.ne(DISMISSED))
                .and(s.PK_ID_TB_01171.ne(excludeId))
                .and(s.CD_HDE_TB_01171.le(end.atStartOfDay()))
                .and(s.CD_HATE_TB_01171.ge(start.atStartOfDay()))
                .limit(1)
                .fetchOne(r -> new SituationRow(r.value1(), r.value2(), r.value3(), null));
    }

    /** the earliest dismissal date of the person, except the given situation; null when there is none */
    public LocalDateTime firstDismissal(int personId, int excludeId) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .select(s.CD_HATE_TB_01171)
                .from(s)
                .where(s.FK_FUNC_TB_01171.eq(personId))
                .and(s.DS_SITAC_TB_01171.eq(DISMISSED))
                .and(notExcluded())
                .and(s.PK_ID_TB_01171.ne(excludeId))
                .orderBy(s.CD_HATE_TB_01171)
                .limit(1)
                .fetchOne(s.CD_HATE_TB_01171);
    }

    /** the situations not excluded, newest first */
    public List<SituationListRow> list(int personId) {
        var s = HS_TB_01171;
        var j = HS_TB_01180;
        return tenant.dsl()
                .select(
                        s.PK_ID_TB_01171,
                        s.DS_SITAC_TB_01171,
                        s.CD_HDE_TB_01171,
                        s.CD_HATE_TB_01171,
                        s.FK_JUST_TB_01180,
                        j.DS_DESC_01180,
                        s.DS_JUST_TB_01180)
                .from(s)
                .leftJoin(j)
                .on(j.PK_ID_HS_TB_01180.eq(s.FK_JUST_TB_01180))
                .where(s.FK_FUNC_TB_01171.eq(personId))
                .and(notExcluded())
                .orderBy(coalesce(s.CD_HDE_TB_01171, s.CD_HATE_TB_01171).desc())
                .fetch(r -> new SituationListRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6(), r.value7()));
    }

    /** a situation of the person (not excluded) with the open period start of the company; null when there is none */
    public SituationRow find(int id, int personId) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .select(s.DS_SITAC_TB_01171, s.CD_HDE_TB_01171, s.CD_HATE_TB_01171, HS_TB_01050.DT_FCH_INI_TB_01050)
                .from(s)
                .join(HS_TB_01170)
                .on(HS_TB_01170.PK_ID_HS_TB_01170.eq(s.FK_FUNC_TB_01171))
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(HS_TB_01170.FK_EMPR_HS_TB_01170))
                .where(s.PK_ID_TB_01171.eq(id))
                .and(s.FK_FUNC_TB_01171.eq(personId))
                .and(notExcluded())
                .fetchOne(r -> new SituationRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** a new situation (start null for a dismissal); justification 0 = none; returns the id */
    public Integer insert(
            int personId, String type, LocalDate start, LocalDate end, int justificationId, String notes) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .insertInto(s)
                .set(s.FK_IDU_TB_01300, SATURNO_USER)
                .set(s.FK_FUNC_TB_01171, personId)
                .set(s.DS_SITAC_TB_01171, type)
                .set(s.CD_HDE_TB_01171, start == null ? null : start.atStartOfDay())
                .set(s.CD_HATE_TB_01171, end.atStartOfDay())
                .set(s.FK_JUST_TB_01180, justificationId)
                .set(s.DS_JUST_TB_01180, notes)
                .set(s.CD_BHMAT_TB_01171, 0)
                .set(s.CD_AVPTEMP_TB_01171, 0)
                .set(s.CK_EXCL_01171, false)
                .set(s.DT_CRIC_01171, currentLocalDateTime())
                .returningResult(s.PK_ID_TB_01171)
                .fetchOne(s.PK_ID_TB_01171);
    }

    public void update(int id, String type, LocalDate start, LocalDate end, int justificationId, String notes) {
        var s = HS_TB_01171;
        tenant.dsl()
                .update(s)
                .set(s.DS_SITAC_TB_01171, type)
                .set(s.CD_HDE_TB_01171, start == null ? null : start.atStartOfDay())
                .set(s.CD_HATE_TB_01171, end.atStartOfDay())
                .set(s.FK_JUST_TB_01180, justificationId)
                .set(s.DS_JUST_TB_01180, notes)
                .where(s.PK_ID_TB_01171.eq(id))
                .execute();
    }

    /** marks a situation of the person as excluded; the number of rows (0 or 1) */
    public int exclude(int id, int personId) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .update(s)
                .set(s.CK_EXCL_01171, true)
                .where(s.PK_ID_TB_01171.eq(id))
                .and(s.FK_FUNC_TB_01171.eq(personId))
                .execute();
    }

    /** the person has a dismissal not excluded */
    public boolean hasDismissal(int personId) {
        var s = HS_TB_01171;
        return tenant.dsl()
                .fetchExists(
                        s,
                        s.FK_FUNC_TB_01171
                                .eq(personId)
                                .and(s.DS_SITAC_TB_01171.eq(DISMISSED))
                                .and(notExcluded()));
    }

    /** the dismissal flag of the person */
    public void setDismissed(int personId, boolean dismissed) {
        tenant.dsl()
                .update(HS_TB_01170)
                .set(HS_TB_01170.CK_DESL_01170, dismissed)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .execute();
    }
}

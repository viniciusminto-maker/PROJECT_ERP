package com.projecterp.ponto.dao.personsextra;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.DT_HIST_HORARIO_FUN;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01330;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * The workday of a person (schedule or roster) with its timeline (dt_hist_horario_fun) in the session's tenant: the
 * person's current schedule/roster, the history, and the schedules (hs_tb_01140) and rosters (hs_tb_01330) to choose.
 * jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class WorkdayDAO {
    /**
     * dt_hist_horario_fun.fk_usu_criacao/fk_usu_exclusao reference the Saturno user table, which has no API users: the
     * API writes 1 there, as before; the real login goes to the operations log (AuditDAO).
     */
    static final int SATURNO_USER = 1;

    private final TenantDsl tenant;

    /** the person's workday now: schedule/roster ids and descriptions, admission and the open period start */
    public record WorkdayPersonRow(
            Integer scheduleId,
            Integer rosterId,
            LocalDateTime admission,
            String name,
            LocalDateTime openPeriodStart,
            String scheduleDescription,
            Integer scheduleCode,
            String rosterDescription,
            Integer rosterCode) {}

    /** a validity of the timeline: H (schedule) or E (roster), the schedule/roster id, its code now and the dates */
    public record HistoryRow(
            Integer id,
            String type,
            Integer referenceId,
            String description,
            LocalDateTime start,
            LocalDateTime end,
            Integer code) {}

    /** a schedule or roster to choose: id, code, description */
    public record ReferenceRow(Integer id, Integer code, String description) {}

    public WorkdayPersonRow person(int personId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        p.FK_HOR_HS_TB_01140,
                        p.FK_SCAL_HS_TB_01140,
                        p.DT_ADMS_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        HS_TB_01050.DT_FCH_INI_TB_01050,
                        HS_TB_01140.DS_DESCRICAO,
                        HS_TB_01140.CD_CODIGO,
                        HS_TB_01330.DS_DESC_TB_01330,
                        HS_TB_01330.CD_COD_TB_01330)
                .from(p)
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(HS_TB_01140)
                .on(HS_TB_01140.PK_ID_01140.eq(p.FK_HOR_HS_TB_01140))
                .leftJoin(HS_TB_01330)
                .on(HS_TB_01330.PK_ID_TB_01330.eq(p.FK_SCAL_HS_TB_01140))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new WorkdayPersonRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9()));
    }

    /** the validities not deleted, by start date, with the current code of the schedule or roster */
    public List<HistoryRow> history(int personId) {
        var h = DT_HIST_HORARIO_FUN;
        var code = when(h.FLG_TIPO.eq("E"), HS_TB_01330.CD_COD_TB_01330).otherwise(HS_TB_01140.CD_CODIGO);
        return tenant.dsl()
                .select(h.PK_HIST_HOR_FUN, h.FLG_TIPO, h.CD_HOR_ESC, h.DS_HOR_ESC, h.DT_INICIAL, h.DT_FINAL, code)
                .from(h)
                .leftJoin(HS_TB_01330)
                .on(HS_TB_01330.PK_ID_TB_01330.eq(h.CD_HOR_ESC))
                .leftJoin(HS_TB_01140)
                .on(HS_TB_01140.PK_ID_01140.eq(h.CD_HOR_ESC))
                .where(h.FK_FUNCIONARIO.eq(personId))
                .and(h.FK_USU_EXCLUSAO.isNull())
                .orderBy(h.DT_INICIAL)
                .fetch(r -> new HistoryRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6(), r.value7()));
    }

    /** a schedule that is not deleted; null when there is none */
    public ReferenceRow schedule(Integer id) {
        if (id == null) return null;
        var s = HS_TB_01140;
        return tenant.dsl()
                .select(s.PK_ID_01140, s.CD_CODIGO, s.DS_DESCRICAO)
                .from(s)
                .where(s.PK_ID_01140.eq(id))
                .and(coalesce(s.CK_EXCLUIDO, inline(false)).isFalse())
                .fetchOne(r -> new ReferenceRow(r.value1(), r.value2(), r.value3()));
    }

    /** a roster that is not deleted; null when there is none */
    public ReferenceRow roster(Integer id) {
        if (id == null) return null;
        var s = HS_TB_01330;
        return tenant.dsl()
                .select(s.PK_ID_TB_01330, s.CD_COD_TB_01330, s.DS_DESC_TB_01330)
                .from(s)
                .where(s.PK_ID_TB_01330.eq(id))
                .and(coalesce(s.CK_EXCL_TB_01330, inline(false)).isFalse())
                .fetchOne(r -> new ReferenceRow(r.value1(), r.value2(), r.value3()));
    }

    public void updateHistory(
            int id, LocalDate start, LocalDate end, String type, Integer referenceId, String description) {
        var h = DT_HIST_HORARIO_FUN;
        tenant.dsl()
                .update(h)
                .set(h.DT_INICIAL, start.atStartOfDay())
                .set(h.DT_FINAL, end == null ? null : end.atStartOfDay())
                .set(h.FLG_TIPO, type)
                .set(h.CD_HOR_ESC, referenceId)
                .set(h.DS_HOR_ESC, description)
                .where(h.PK_HIST_HOR_FUN.eq(id))
                .execute();
    }

    public void insertHistory(
            String type, int personId, Integer referenceId, String description, LocalDate start, LocalDate end) {
        var h = DT_HIST_HORARIO_FUN;
        tenant.dsl()
                .insertInto(h)
                .set(h.FLG_TIPO, type)
                .set(h.FK_FUNCIONARIO, personId)
                .set(h.CD_HOR_ESC, referenceId)
                .set(h.DS_HOR_ESC, description)
                .set(h.DT_INICIAL, start.atStartOfDay())
                .set(h.DT_FINAL, end == null ? null : end.atStartOfDay())
                .set(h.FK_USU_CRIACAO, SATURNO_USER)
                .set(h.DT_USU_CRIACAO, currentLocalDateTime())
                .execute();
    }

    /** a validity is never deleted: it is marked with who/when deleted */
    public void deleteHistory(int id) {
        var h = DT_HIST_HORARIO_FUN;
        tenant.dsl()
                .update(h)
                .set(h.FK_USU_EXCLUSAO, SATURNO_USER)
                .set(h.DT_USU_EXCLUSAO, currentLocalDateTime())
                .where(h.PK_HIST_HOR_FUN.eq(id))
                .execute();
    }

    /** the person works on this schedule now (and on no roster) */
    public void setSchedule(Integer scheduleId, int personId) {
        tenant.dsl()
                .update(HS_TB_01170)
                .set(HS_TB_01170.FK_HOR_HS_TB_01140, scheduleId)
                .setNull(HS_TB_01170.FK_SCAL_HS_TB_01140)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .execute();
    }

    /** the person works on this roster now */
    public void setRoster(Integer rosterId, int personId) {
        tenant.dsl()
                .update(HS_TB_01170)
                .set(HS_TB_01170.FK_SCAL_HS_TB_01140, rosterId)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .execute();
    }
}

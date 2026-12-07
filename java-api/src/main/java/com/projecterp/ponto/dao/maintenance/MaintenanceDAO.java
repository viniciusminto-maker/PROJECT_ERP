package com.projecterp.ponto.dao.maintenance;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01080;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01090;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01130;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01150;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01330;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01400;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01600;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01701;
import static org.jooq.impl.DSL.boolOr;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.round;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.trim;
import static org.jooq.impl.DSL.upper;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Routines -> General maintenance in the session's tenant (as the Saturno "(100727) MANUTENCAO GERAL"): every change
 * keeps the previous value of each person in hs_tb_01600 under a sequence number, so it can be undone. The option code
 * (Saturno codes) picks the GENERATED column of the person (or of hs_tb_01175 for the face recognition flag) here, in
 * one map; nothing is built from text. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class MaintenanceDAO {
    /** hs_tb_01600.id_usuario: the Saturno user (no API users there); 1, as before; the login goes to ds_login_api */
    private static final int SATURNO_USER = 1;

    /* option codes with a special rule */
    static final int OPTION_MONTHLY_BASE = 12;
    static final int OPTION_IN_ITINERE = 15;
    static final int OPTION_FACE = 25;

    /** the base hours of absence/holiday/vacation/day off follow the monthly base: monthly / 30 */
    private static final BigDecimal DAYS_IN_MONTH = BigDecimal.valueOf(30);

    private final TenantDsl tenant;

    /** a referenced registration: its table, key, code and description, and the person column that points to it */
    private record Reference(
            Table<Record> table,
            TableField<Record, Integer> key,
            Field<?> code,
            Field<String> description,
            TableField<Record, Integer> personColumn) {}

    private static final Reference ROSTER = new Reference(
            HS_TB_01330,
            HS_TB_01330.PK_ID_TB_01330,
            HS_TB_01330.CD_COD_TB_01330,
            HS_TB_01330.DS_DESC_TB_01330,
            HS_TB_01170.FK_SCAL_HS_TB_01140);

    private static Reference schedule(TableField<Record, Integer> personColumn) {
        return new Reference(
                HS_TB_01140, HS_TB_01140.PK_ID_01140, HS_TB_01140.CD_CODIGO, HS_TB_01140.DS_DESCRICAO, personColumn);
    }

    private static final Map<Integer, Reference> REFERENCES = Map.ofEntries(
            Map.entry(
                    0,
                    new Reference(
                            HS_TB_01050,
                            HS_TB_01050.PK_ID_TB_01050,
                            HS_TB_01050.CD_COD_TB_01050,
                            HS_TB_01050.DS_RZ_TB_01050,
                            HS_TB_01170.FK_EMPR_HS_TB_01170)),
            Map.entry(
                    1,
                    new Reference(
                            HS_TB_01160,
                            HS_TB_01160.PK_ID_01160,
                            HS_TB_01160.CD_COD_01160,
                            HS_TB_01160.DS_DESC_01160,
                            HS_TB_01170.FK_CARG_HS_TB_01170)),
            Map.entry(
                    2,
                    new Reference(
                            HS_TB_01060,
                            HS_TB_01060.PK_ID_TB_01060,
                            HS_TB_01060.CD_COD_TB_01060,
                            HS_TB_01060.DS_DES_TB_01060,
                            HS_TB_01170.FK_DPT_HS_TB_01170)),
            Map.entry(
                    3,
                    new Reference(
                            HS_TB_01150,
                            HS_TB_01150.PK_ID_01150,
                            HS_TB_01150.CD_COD_01150,
                            HS_TB_01150.DS_DESC_01150,
                            HS_TB_01170.FK_CTRC_HS_TB_01170)),
            Map.entry(
                    4,
                    new Reference(
                            HS_TB_01120,
                            HS_TB_01120.PK_ID_01120,
                            HS_TB_01120.CD_COD_01120,
                            HS_TB_01120.DS_DESC_01120,
                            HS_TB_01170.FK_PRD_HS_TB_01120)),
            Map.entry(
                    5,
                    new Reference(
                            HS_TB_01130,
                            HS_TB_01130.PK_ID_01130,
                            HS_TB_01130.CD_COD_01130,
                            HS_TB_01130.DS_DESC_01130,
                            HS_TB_01170.FK_CALN_HS_TB_01130)),
            Map.entry(
                    6,
                    new Reference(
                            HS_TB_01090,
                            HS_TB_01090.PK_ID_01090,
                            HS_TB_01090.CD_COD_01090,
                            HS_TB_01090.DS_DESC_01090,
                            HS_TB_01170.FK_TATR_HS_TB_01190)),
            Map.entry(
                    7,
                    new Reference(
                            HS_TB_01080,
                            HS_TB_01080.PK_ID_01080,
                            HS_TB_01080.CD_COD_01080,
                            HS_TB_01080.DS_DESC_01080,
                            HS_TB_01170.FK_THEX_HS_TB_01180)),
            Map.entry(
                    8,
                    new Reference(
                            HS_TB_01400,
                            HS_TB_01400.PK_ID_TB_01400,
                            HS_TB_01400.CD_CODIGO,
                            HS_TB_01400.DS_DESCRICAO,
                            HS_TB_01170.FK_LOCALIZACAO_TB_01400)),
            Map.entry(9, schedule(HS_TB_01170.FK_HOR_HS_TB_01140)),
            Map.entry(10, ROSTER),
            Map.entry(20, schedule(HS_TB_01170.FK_HR_ALT1_HS_TB_01140)),
            Map.entry(21, schedule(HS_TB_01170.FK_HR_ALT2_HS_TB_01140)),
            Map.entry(22, schedule(HS_TB_01170.FK_HR_ALT3_HS_TB_01140)));

    /** minutes options: the person column */
    private static final Map<Integer, TableField<Record, Integer>> MINUTES = Map.of(
            OPTION_MONTHLY_BASE, HS_TB_01170.CD_BASE_HORASMES, OPTION_IN_ITINERE, HS_TB_01170.CD_INT_VAL_TB_01170);

    /** flag options of the person: the person column */
    private static final Map<Integer, TableField<Record, Boolean>> FLAGS = Map.of(
            16, HS_TB_01170.CK_ISTMARC_TB_01170,
            17, HS_TB_01170.CK_FERIADO_DIANORMAL,
            18, HS_TB_01170.CK_HORAEXTRA_REFEICAO,
            19, HS_TB_01170.CK_PREASSINALADO_REFEICAO);

    /* ------------------------------------------------------------------ rows */

    /** a person of the selection screen */
    public record PersonRow(
            Integer personId,
            String name,
            String payrollCode,
            Long badge,
            String company,
            String department,
            String jobTitle,
            String workday,
            String parameter,
            boolean dismissed) {}

    /** the selection filters (null = not filtered); status: active, dismissed or all */
    public record PersonFilter(
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            Integer costCenterId,
            Integer scheduleId,
            Integer rosterId,
            Integer parameterId,
            String status,
            String query,
            Integer batchId) {}

    /** a row of a maintenance sequence */
    public record SequenceRow(
            Integer personId, Integer option, String from, String to, LocalDate since, boolean reverted) {}

    /** a maintenance of the history list (one per sequence) */
    public record HistoryRow(
            Integer sequence,
            Integer option,
            int personCount,
            LocalDateTime when,
            String who,
            String to,
            LocalDate since,
            LocalDateTime start,
            LocalDateTime end,
            String situationType,
            boolean reverted,
            LocalDateTime revertedAt) {}

    /** a person of one maintenance: before and after */
    public record HistoryDetailRow(String name, String payrollCode, String from, String to) {}

    /** code (as text) and description of a referenced registration */
    public record ReferenceText(String code, String description) {}

    /* ------------------------------------------------------------------ access */

    /** the persons among the ids that are not deleted and are in the companies (null = every company) */
    public List<Integer> accessible(Collection<Integer> personIds, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.in(personIds))
                .and(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(PersonConditions.companyScope(p, companyIds))
                .fetch(p.PK_ID_HS_TB_01170);
    }

    /** the sequence numbers are taken one at a time */
    public void lockSequences() {
        // jOOQ has no LOCK TABLE statement: a template whose only part is the generated table (no value is bound)
        tenant.dsl().execute("LOCK TABLE {0} IN EXCLUSIVE MODE", HS_TB_01600);
    }

    public int nextSequence() {
        Integer s = tenant.dsl()
                .select(coalesce(max(HS_TB_01600.NM_SEQUENCIA), inline(0)).plus(1))
                .from(HS_TB_01600)
                .fetchOne(0, Integer.class);
        return s == null ? 1 : s;
    }

    /** the referenced registration exists (deleted ones too, as before) */
    public boolean referenceExists(int option, int id) {
        Reference r = REFERENCES.get(option);
        return r != null && tenant.dsl().fetchExists(r.table(), r.key().eq(id));
    }

    /* ------------------------------------------------------------------ apply (log the previous value, then change) */

    private void logPrevious(
            int sequence,
            int option,
            String to,
            String who,
            Collection<Integer> people,
            Table<Record> source,
            TableField<Record, Integer> personKey,
            Field<String> previous,
            Field<Boolean> enabled) {
        var u = HS_TB_01600;
        // without a value the column is left out and keeps its DEFAULT (false), as the legacy insert did
        List<Field<?>> columns = new ArrayList<>(List.of(
                u.NM_SEQUENCIA,
                u.ID_USUARIO,
                u.ID_FUNCIONARIO,
                u.CD_OPCAO,
                u.VL_DE,
                u.VL_PARA,
                u.DT_ALTERACAO,
                u.DS_LOGIN_API));
        List<Field<?>> values = new ArrayList<>(List.of(
                val(sequence, SQLDataType.INTEGER),
                val(SATURNO_USER, SQLDataType.INTEGER),
                personKey,
                val(option, SQLDataType.INTEGER),
                previous,
                val(to, SQLDataType.VARCHAR),
                currentLocalDateTime(),
                val(who, SQLDataType.VARCHAR)));
        if (enabled != null) {
            columns.add(u.FL_HABILITADO);
            values.add(enabled);
        }
        tenant.dsl()
                .insertInto(u, columns)
                .select(select(values).from(source).where(personKey.in(people)))
                .execute();
    }

    private void logPersons(
            int sequence, int option, String to, String who, Collection<Integer> people, Field<String> previous) {
        logPrevious(sequence, option, to, who, people, HS_TB_01170, HS_TB_01170.PK_ID_HS_TB_01170, previous, null);
    }

    /** a reference option (company, job title, ... alternative schedules) */
    public int applyReference(int option, int sequence, int value, String who, Collection<Integer> people) {
        TableField<Record, Integer> column = REFERENCES.get(option).personColumn();
        logPersons(sequence, option, String.valueOf(value), who, people, column.cast(String.class));
        return tenant.dsl()
                .update(HS_TB_01170)
                .set(column, value)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.in(people))
                .execute();
    }

    /** the employee category (0 monthly, 1 hourly, 2 intern, 3 teacher) */
    public int applyCategory(int option, int sequence, int value, String who, Collection<Integer> people) {
        var p = HS_TB_01170;
        logPersons(
                sequence,
                option,
                String.valueOf(value),
                who,
                people,
                coalesce(p.CD_TIP_CATG_TB_01170, inline(0)).cast(String.class));
        return tenant.dsl()
                .update(p)
                .set(p.CD_TIP_CATG_TB_01170, value)
                .where(p.PK_ID_HS_TB_01170.in(people))
                .execute();
    }

    /** a minutes option; the monthly base also sets the day bases, in itinere also enables it (Saturno) */
    public int applyMinutes(int option, int sequence, int minutes, String who, Collection<Integer> people) {
        var p = HS_TB_01170;
        TableField<Record, Integer> column = MINUTES.get(option);
        logPrevious(
                sequence,
                option,
                String.valueOf(minutes),
                who,
                people,
                p,
                p.PK_ID_HS_TB_01170,
                column.cast(String.class),
                coalesce(p.CK_HINTNES_TB_01170, inline(false)));
        var update = tenant.dsl().update(p).set(column, minutes);
        if (option == OPTION_MONTHLY_BASE) {
            int day = BigDecimal.valueOf(minutes)
                    .divide(DAYS_IN_MONTH, 0, RoundingMode.HALF_UP)
                    .intValue();
            update = update.set(p.CD_BASE_AFASTAMENTO, day)
                    .set(p.CD_BASE_FERIADO, day)
                    .set(p.CD_BASE_FERIAS, day)
                    .set(p.CD_BASE_FOLGA, day);
        } else if (option == OPTION_IN_ITINERE) update = update.set(p.CK_HINTNES_TB_01170, true);
        return update.where(p.PK_ID_HS_TB_01170.in(people)).execute();
    }

    /** a flag of the person or, for the face recognition, of the documents record (hs_tb_01175) */
    public int applyFlag(int option, int sequence, boolean value, String who, Collection<Integer> people) {
        if (option == OPTION_FACE) {
            var d = HS_TB_01175;
            logPrevious(
                    sequence,
                    option,
                    String.valueOf(value),
                    who,
                    people,
                    d,
                    d.FK_ID_TB_01170,
                    coalesce(d.CK_HABILITA_REC_FACIAL, inline(false)).cast(String.class),
                    null);
            return tenant.dsl()
                    .update(d)
                    .set(d.CK_HABILITA_REC_FACIAL, value)
                    .where(d.FK_ID_TB_01170.in(people))
                    .execute();
        }
        TableField<Record, Boolean> column = FLAGS.get(option);
        logPersons(
                sequence,
                option,
                String.valueOf(value),
                who,
                people,
                coalesce(column, inline(false)).cast(String.class));
        return tenant.dsl()
                .update(HS_TB_01170)
                .set(column, value)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.in(people))
                .execute();
    }

    /** the salary: a percentage (rounded to cents) or an amount added */
    public int applySalary(
            int option,
            int sequence,
            BigDecimal value,
            boolean percent,
            String to,
            String who,
            Collection<Integer> people) {
        var p = HS_TB_01170;
        logPersons(sequence, option, to, who, people, p.VL_SAL_HS_TB_01170.cast(String.class));
        Field<BigDecimal> current = coalesce(p.VL_SAL_HS_TB_01170, inline(BigDecimal.ZERO));
        Field<BigDecimal> next = percent
                ? round(current.mul(inline(BigDecimal.ONE).plus(val(value).div(inline(BigDecimal.valueOf(100))))), 2)
                : current.plus(val(value));
        return tenant.dsl()
                .update(p)
                .set(p.VL_SAL_HS_TB_01170, next)
                .where(p.PK_ID_HS_TB_01170.in(people))
                .execute();
    }

    /** a workday change (schedule/roster from a date) of one person: from "H:id"/"E:id" to "H:id"/"E:id" */
    public void logWorkday(
            int sequence, int personId, int option, String from, String to, String who, LocalDate since) {
        var u = HS_TB_01600;
        tenant.dsl()
                .insertInto(u)
                .set(u.NM_SEQUENCIA, sequence)
                .set(u.ID_USUARIO, SATURNO_USER)
                .set(u.ID_FUNCIONARIO, personId)
                .set(u.CD_OPCAO, option)
                .set(u.VL_DE, from)
                .set(u.VL_PARA, to)
                .set(u.DT_ALTERACAO, currentLocalDateTime())
                .set(u.DS_LOGIN_API, who)
                .set(u.DS_DESDE_API, since)
                .execute();
    }

    /** a situation launched for one person: the type and the situation id (to undo) */
    public void logSituation(
            int sequence,
            int personId,
            int option,
            String type,
            String situationId,
            LocalDate start,
            LocalDate end,
            String who) {
        var u = HS_TB_01600;
        tenant.dsl()
                .insertInto(u)
                .set(u.NM_SEQUENCIA, sequence)
                .set(u.ID_USUARIO, SATURNO_USER)
                .set(u.ID_FUNCIONARIO, personId)
                .set(u.CD_OPCAO, option)
                .set(u.VL_DE, type)
                .set(u.VL_PARA, situationId)
                .set(u.DT_ALTERACAO, currentLocalDateTime())
                .set(u.DT_INI_FERIAS, start == null ? null : start.atStartOfDay())
                .set(u.DT_FIM_FERIAS, end == null ? null : end.atStartOfDay())
                .set(u.DS_LOGIN_API, who)
                .execute();
    }

    /* ------------------------------------------------------------------ undo */

    public List<SequenceRow> sequenceRows(int sequence) {
        var u = HS_TB_01600;
        return tenant.dsl()
                .select(u.ID_FUNCIONARIO, u.CD_OPCAO, u.VL_DE, u.VL_PARA, u.DS_DESDE_API, u.CK_REVERTIDO_API)
                .from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .orderBy(u.PK_ID_TB_01600)
                .fetch(r -> new SequenceRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), Boolean.TRUE.equals(r.value6())));
    }

    /** a later maintenance (not undone) on the same option of the same persons; null when there is none */
    public Integer laterOnSameField(int sequence) {
        var a = HS_TB_01600.as("a");
        var b = HS_TB_01600.as("b");
        return tenant.dsl()
                .select(b.NM_SEQUENCIA)
                .from(a)
                .join(b)
                .on(b.ID_FUNCIONARIO.eq(a.ID_FUNCIONARIO))
                .and(b.CD_OPCAO.eq(a.CD_OPCAO))
                .and(b.NM_SEQUENCIA.gt(a.NM_SEQUENCIA))
                .and(b.CK_REVERTIDO_API.isFalse())
                .where(a.NM_SEQUENCIA.eq(sequence))
                .orderBy(b.NM_SEQUENCIA.desc())
                .limit(1)
                .fetchOne(b.NM_SEQUENCIA);
    }

    private static Field<Integer> previousInt(Field<String> from) {
        return nullif(from, inline("")).cast(Integer.class);
    }

    /** puts back the previous reference of each person */
    public int undoReference(int option, int sequence) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        return tenant.dsl()
                .update(p)
                .set(REFERENCES.get(option).personColumn(), previousInt(u.VL_DE))
                .from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .execute();
    }

    public int undoCategory(int sequence) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        return tenant.dsl()
                .update(p)
                .set(p.CD_TIP_CATG_TB_01170, coalesce(previousInt(u.VL_DE), inline(0)))
                .from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .execute();
    }

    public int undoMinutes(int option, int sequence) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        Field<Integer> previous = coalesce(previousInt(u.VL_DE), inline(0));
        var update = tenant.dsl().update(p).set(MINUTES.get(option), previous);
        if (option == OPTION_MONTHLY_BASE) {
            Field<Integer> day =
                    round(previous.div(inline(new BigDecimal("30.0")))).cast(Integer.class);
            update = update.set(p.CD_BASE_AFASTAMENTO, day)
                    .set(p.CD_BASE_FERIADO, day)
                    .set(p.CD_BASE_FERIAS, day)
                    .set(p.CD_BASE_FOLGA, day);
        } else if (option == OPTION_IN_ITINERE)
            update = update.set(p.CK_HINTNES_TB_01170, coalesce(u.FL_HABILITADO, inline(false)));
        return update.from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .execute();
    }

    public int undoFlag(int option, int sequence) {
        var u = HS_TB_01600;
        Field<Boolean> previous = coalesce(nullif(u.VL_DE, inline("")).cast(Boolean.class), inline(false));
        if (option == OPTION_FACE) {
            var d = HS_TB_01175;
            return tenant.dsl()
                    .update(d)
                    .set(d.CK_HABILITA_REC_FACIAL, previous)
                    .from(u)
                    .where(u.NM_SEQUENCIA.eq(sequence))
                    .and(d.FK_ID_TB_01170.eq(u.ID_FUNCIONARIO))
                    .execute();
        }
        var p = HS_TB_01170;
        return tenant.dsl()
                .update(p)
                .set(FLAGS.get(option), previous)
                .from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .execute();
    }

    public int undoSalary(int sequence) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        return tenant.dsl()
                .update(p)
                .set(p.VL_SAL_HS_TB_01170, nullif(u.VL_DE, inline("")).cast(BigDecimal.class))
                .from(u)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .execute();
    }

    public void markReverted(int sequence, String who) {
        var u = HS_TB_01600;
        tenant.dsl()
                .update(u)
                .set(u.CK_REVERTIDO_API, true)
                .set(u.DT_REVERTIDO_API, currentLocalDateTime())
                .set(u.DS_REVERTIDO_POR_API, who)
                .where(u.NM_SEQUENCIA.eq(sequence))
                .execute();
    }

    /* ------------------------------------------------------------------ screens */

    /** the persons of the selection (as the Saturno filters), by name, at most 5000 */
    public List<PersonRow> people(PersonFilter f, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        var d = HS_TB_01060;
        var c = HS_TB_01160;
        var h = HS_TB_01140;
        var es = HS_TB_01330;
        var pr = HS_TB_01120;
        Condition where = coalesce(p.CK_EXCL_01170, inline(false))
                .isFalse()
                .and(PersonConditions.companyScope(p, companyIds))
                .and(eqIfSet(p.FK_EMPR_HS_TB_01170, f.companyId()))
                .and(eqIfSet(p.FK_DPT_HS_TB_01170, f.departmentId()))
                .and(eqIfSet(p.FK_CARG_HS_TB_01170, f.jobTitleId()))
                .and(eqIfSet(p.FK_CTRC_HS_TB_01170, f.costCenterId()))
                .and(eqIfSet(p.FK_HOR_HS_TB_01140, f.scheduleId()))
                .and(eqIfSet(p.FK_SCAL_HS_TB_01140, f.rosterId()))
                .and(eqIfSet(p.FK_PRD_HS_TB_01120, f.parameterId()))
                .and(status(p.CK_DESL_01170, f.status()))
                .and(search(f.query()));
        if (f.batchId() != null)
            where = where.and(p.PK_ID_HS_TB_01170.in(select(HS_TB_01701.FK_ID_TB_01170)
                    .from(HS_TB_01701)
                    .where(HS_TB_01701.FK_ID_TB_01700.eq(f.batchId()))));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        trim(p.NM_CODF_HS_TB_01170),
                        p.NM_CODCH_HS_TB_01170,
                        e.DS_RZ_TB_01050,
                        d.DS_DES_TB_01060,
                        c.DS_DESC_01160,
                        coalesce(es.DS_DESC_TB_01330, h.DS_DESCRICAO),
                        pr.DS_DESC_01120,
                        coalesce(p.CK_DESL_01170, inline(false)))
                .from(p)
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(d)
                .on(d.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .leftJoin(h)
                .on(h.PK_ID_01140.eq(p.FK_HOR_HS_TB_01140))
                .leftJoin(es)
                .on(es.PK_ID_TB_01330.eq(p.FK_SCAL_HS_TB_01140))
                .leftJoin(pr)
                .on(pr.PK_ID_01120.eq(p.FK_PRD_HS_TB_01120))
                .where(where)
                .orderBy(p.DS_NOME_HS_TB_01170)
                .limit(5000)
                .fetch(r -> new PersonRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        Boolean.TRUE.equals(r.value10())));
    }

    private static Condition eqIfSet(Field<Integer> column, Integer value) {
        return value == null ? noCondition() : column.eq(value);
    }

    /** active (default), dismissed or all */
    private static Condition status(Field<Boolean> dismissed, String status) {
        if ("all".equals(status)) return noCondition();
        return coalesce(dismissed, inline(false)).eq(inline("dismissed".equals(status)));
    }

    private static final String ACCENTED = "ÁÀÂÃÉÊÍÓÔÕÚÇ";
    private static final String PLAIN = "AAAAEEIOOOUC";

    /** name without accents contains the text, or the badge or payroll code is the text */
    private static Condition search(String q) {
        if (q == null || q.isBlank()) return noCondition();
        String text = q.trim();
        var p = HS_TB_01170;
        Field<String> name = DSL.translate(upper(p.DS_NOME_HS_TB_01170), inline(ACCENTED), inline(PLAIN));
        Field<String> wanted = DSL.translate(upper(val(text)), inline(ACCENTED), inline(PLAIN));
        return name.contains(wanted)
                .or(p.NM_CODCH_HS_TB_01170.cast(String.class).eq(text))
                .or(trim(p.NM_CODF_HS_TB_01170).eq(text));
    }

    /** the last 200 maintenances, newest first */
    public List<HistoryRow> history() {
        var u = HS_TB_01600;
        return tenant.dsl()
                .select(
                        u.NM_SEQUENCIA,
                        min(u.CD_OPCAO),
                        count(),
                        max(u.DT_ALTERACAO),
                        max(u.DS_LOGIN_API),
                        max(u.VL_PARA),
                        max(u.DS_DESDE_API),
                        min(u.DT_INI_FERIAS),
                        max(u.DT_FIM_FERIAS),
                        max(u.VL_DE).filterWhere(u.CD_OPCAO.eq(27)),
                        boolOr(u.CK_REVERTIDO_API),
                        max(u.DT_REVERTIDO_API))
                .from(u)
                .groupBy(u.NM_SEQUENCIA)
                .orderBy(u.NM_SEQUENCIA.desc())
                .limit(200)
                .fetch(r -> new HistoryRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10(),
                        Boolean.TRUE.equals(r.value11()),
                        r.value12()));
    }

    /** code and description of the registration an option points to (a roster when asked); null when there is none */
    public ReferenceText describe(int option, boolean roster, int id) {
        Reference r = roster ? ROSTER : REFERENCES.get(option);
        if (r == null) return null;
        return tenant.dsl()
                .select(r.code().cast(String.class), r.description())
                .from(r.table())
                .where(r.key().eq(id))
                .fetchOne(x -> new ReferenceText(x.value1(), x.value2()));
    }

    /** the persons of one maintenance (only the caller's companies), by name */
    public List<HistoryDetailRow> historyDetail(int sequence, Collection<Integer> companyIds) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170, trim(p.NM_CODF_HS_TB_01170), u.VL_DE, u.VL_PARA)
                .from(u)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                .where(u.NM_SEQUENCIA.eq(sequence))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new HistoryDetailRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the maintenance has a person outside the companies */
    public boolean hasPersonOutside(int sequence, Collection<Integer> companyIds) {
        var u = HS_TB_01600;
        var p = HS_TB_01170;
        return tenant.dsl()
                .fetchExists(select(inline(1))
                        .from(u)
                        .join(p)
                        .on(p.PK_ID_HS_TB_01170.eq(u.ID_FUNCIONARIO))
                        .where(u.NM_SEQUENCIA.eq(sequence))
                        .and(p.FK_EMPR_HS_TB_01170.notIn(companyIds)));
    }
}

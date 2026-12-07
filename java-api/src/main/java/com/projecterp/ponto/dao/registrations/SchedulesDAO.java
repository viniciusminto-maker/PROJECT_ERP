package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

/*
 * Work schedules (hs_tb_01140, Saturno table) of the session's tenant. The table has one set of columns per weekday
 * (cd_<day>_<time>, cd_<day>_<time>_referencia, ck_<day>_...), read and written here by the generated table's fields
 * looked up by name (an unknown name is an error, never SQL text). A deleted schedule keeps its row (ck_excluido).
 */
@Repository
@RequiredArgsConstructor
public class SchedulesDAO {
    /** weekday prefixes of the columns, Sunday first (also the index stored in cd_dsr / cd_compensado and the bit of cd_dsr_extra / cd_compensado_extra) */
    public static final List<String> DAY_KEYS = List.of("dom", "seg", "ter", "qua", "qui", "sex", "sab");

    /** the times of a day; each has a "_referencia" column (days added to the date: 0, 1 or 2) */
    public static final List<String> TIME_FIELDS = List.of(
            "entrada",
            "saidarefeicao",
            "entradarefeicao",
            "saida",
            "virada",
            "flexivel_entrada",
            "flexivel_saida",
            "cafe_a_entrada",
            "cafe_a_saida",
            "cafe_b_entrada",
            "cafe_b_saida");

    private final TenantDsl tenant;

    /**
     * a day of a schedule: times and references by TIME_FIELDS name (null = empty), worked/deducted minutes, the
     * options, and the internal alternative reference (null on update = keep the stored one)
     */
    public record ScheduleDayRow(
            Map<String, Integer> times,
            Map<String, Integer> references,
            Integer worked,
            Integer deducted,
            boolean flexible,
            boolean breakA,
            boolean breakB,
            boolean art71,
            Integer alternativeReference) {}

    /** a schedule as stored; minutes in the time columns; activeEmployees only in the list */
    public record ScheduleRow(
            Integer id,
            Integer code,
            String description,
            boolean byWorkday,
            boolean compensatesLateness,
            Integer weeklyRestDay,
            Integer extraWeeklyRestDays,
            Integer compensatedDay,
            Integer extraCompensatedDays,
            Integer weeklyMinutes,
            Integer breakAMinutes,
            Integer breakBMinutes,
            boolean singleFlexible,
            Integer art71Minutes,
            List<ScheduleDayRow> days,
            Long activeEmployees) {}

    private static Field<Object> column(String name) {
        Field<?> f = HS_TB_01140.field(name);
        if (f == null) throw new IllegalStateException("hs_tb_01140 has no column " + name);
        @SuppressWarnings("unchecked")
        Field<Object> o = (Field<Object>) f;
        return o;
    }

    private static Integer integer(Record r, String name) {
        return r.get(column(name), Integer.class);
    }

    private static boolean flag(Record r, String name) {
        return Boolean.TRUE.equals(r.get(column(name), Boolean.class));
    }

    private static Condition notDeleted() {
        return coalesce(HS_TB_01140.CK_EXCLUIDO, inline(false)).isFalse();
    }

    private static ScheduleRow row(Record r, Long activeEmployees) {
        List<ScheduleDayRow> days = new ArrayList<>();
        for (String d : DAY_KEYS) {
            Map<String, Integer> times = new LinkedHashMap<>();
            Map<String, Integer> refs = new LinkedHashMap<>();
            for (String t : TIME_FIELDS) {
                times.put(t, integer(r, "cd_" + d + "_" + t));
                refs.put(t, integer(r, "cd_" + d + "_" + t + "_referencia"));
            }
            days.add(new ScheduleDayRow(
                    times,
                    refs,
                    integer(r, "cd_" + d + "_jornada_trabalhada"),
                    integer(r, "cd_" + d + "_jornada_descontada"),
                    flag(r, "ck_" + d + "_flexivel_utiliza"),
                    flag(r, "ck_" + d + "_cafe_a_utiliza"),
                    flag(r, "ck_" + d + "_cafe_b_utiliza"),
                    flag(r, "ck_" + d + "_art71_habilita"),
                    integer(r, "cd_" + d + "_referencia_alternativo")));
        }
        var h = HS_TB_01140;
        return new ScheduleRow(
                r.get(h.PK_ID_01140),
                r.get(h.CD_CODIGO),
                r.get(h.DS_DESCRICAO),
                Boolean.TRUE.equals(r.get(h.CK_APONTA_PELA_JORNADA)),
                Boolean.TRUE.equals(r.get(h.CK_COMPENSA_ATRASO)),
                r.get(h.CD_DSR, Integer.class),
                r.get(h.CD_DSR_EXTRA, Integer.class),
                r.get(h.CD_COMPENSADO, Integer.class),
                r.get(h.CD_COMPENSADO_EXTRA, Integer.class),
                r.get(h.CD_JORNADA_SEMANAL),
                r.get(h.CD_TEMPO_CAFE_A),
                r.get(h.CD_TEMPO_CAFE_B),
                Boolean.TRUE.equals(r.get(h.CK_FLEXIVEL_UNICO)),
                r.get(h.CD_ART71_TEMPO),
                days,
                activeEmployees);
    }

    /** the schedules not deleted with their active employees, by code */
    public List<ScheduleRow> list() {
        var h = HS_TB_01140;
        var p = HS_TB_01170;
        Field<Integer> people = field(selectCount()
                        .from(p)
                        .where(p.FK_HOR_HS_TB_01140.eq(h.PK_ID_01140))
                        .and(PersonConditions.activePerson(p)))
                .as("active_employees");
        return tenant.dsl()
                .select(h.fields())
                .select(people)
                .from(h)
                .where(notDeleted())
                .orderBy(h.CD_CODIGO)
                .fetch(r -> row(r, r.get(people).longValue()));
    }

    /** a schedule (deleted or not); null when there is none */
    public ScheduleRow find(int id) {
        return tenant.dsl()
                .selectFrom(HS_TB_01140)
                .where(HS_TB_01140.PK_ID_01140.eq(id))
                .fetchOne(r -> row(r, null));
    }

    /** another schedule not deleted with this code */
    public boolean codeInUse(int code, int exceptId) {
        var h = HS_TB_01140;
        return tenant.dsl()
                .fetchExists(h, h.CD_CODIGO.eq(code).and(notDeleted()).and(h.PK_ID_01140.ne(exceptId)));
    }

    /** column -> value of the whole schedule as the screen edits it */
    private static Map<Field<Object>, Object> values(ScheduleRow s) {
        var h = HS_TB_01140;
        Map<Field<Object>, Object> v = new LinkedHashMap<>();
        v.put(column(h.CD_CODIGO.getName()), s.code());
        v.put(column(h.DS_DESCRICAO.getName()), s.description());
        v.put(column(h.CK_APONTA_PELA_JORNADA.getName()), s.byWorkday());
        v.put(column(h.CK_COMPENSA_ATRASO.getName()), s.compensatesLateness());
        v.put(column(h.CD_TEMPO_CAFE_A.getName()), s.breakAMinutes());
        v.put(column(h.CD_TEMPO_CAFE_B.getName()), s.breakBMinutes());
        v.put(column(h.CK_FLEXIVEL_UNICO.getName()), s.singleFlexible());
        v.put(column(h.CD_ART71_TEMPO.getName()), s.art71Minutes());
        v.put(column(h.CD_DSR.getName()), s.weeklyRestDay());
        v.put(column(h.CD_DSR_EXTRA.getName()), s.extraWeeklyRestDays());
        v.put(column(h.CD_COMPENSADO.getName()), s.compensatedDay());
        v.put(column(h.CD_COMPENSADO_EXTRA.getName()), s.extraCompensatedDays());
        v.put(column(h.CK_EXCLUIDO.getName()), false);
        v.put(column(h.CD_JORNADA_SEMANAL.getName()), s.weeklyMinutes());
        for (int i = 0; i < DAY_KEYS.size(); i++) {
            String d = DAY_KEYS.get(i);
            ScheduleDayRow day = s.days().get(i);
            for (String t : TIME_FIELDS) {
                v.put(column("cd_" + d + "_" + t), day.times().get(t));
                v.put(
                        column("cd_" + d + "_" + t + "_referencia"),
                        day.references().get(t));
            }
            v.put(column("cd_" + d + "_jornada_trabalhada"), day.worked());
            v.put(column("cd_" + d + "_jornada_descontada"), day.deducted());
            if (day.alternativeReference() != null)
                v.put(column("cd_" + d + "_referencia_alternativo"), day.alternativeReference());
            v.put(column("ck_" + d + "_referencia_manual"), false);
            v.put(column("ck_" + d + "_flexivel_utiliza"), day.flexible());
            v.put(column("ck_" + d + "_cafe_a_utiliza"), day.breakA());
            v.put(column("ck_" + d + "_cafe_b_utiliza"), day.breakB());
            v.put(column("ck_" + d + "_art71_habilita"), day.art71());
        }
        return v;
    }

    /** a new schedule (compensation type A); its id */
    public int insert(ScheduleRow s) {
        var h = HS_TB_01140;
        Map<Field<Object>, Object> v = values(s);
        v.put(column(h.ST_COMPENSA_TIPO.getName()), "A");
        return tenant.dsl().insertInto(h).set(v).returningResult(h.PK_ID_01140).fetchOne(h.PK_ID_01140);
    }

    /** saves the schedule (the alternative references stay); false when there is none */
    public boolean update(int id, ScheduleRow s) {
        return tenant.dsl()
                        .update(HS_TB_01140)
                        .set(values(s))
                        .where(HS_TB_01140.PK_ID_01140.eq(id))
                        .execute()
                != 0;
    }

    /** the schedule leaves the lists (the row stays) */
    public void markDeleted(int id) {
        tenant.dsl()
                .update(HS_TB_01140)
                .set(HS_TB_01140.CK_EXCLUIDO, true)
                .where(HS_TB_01140.PK_ID_01140.eq(id))
                .execute();
    }
}

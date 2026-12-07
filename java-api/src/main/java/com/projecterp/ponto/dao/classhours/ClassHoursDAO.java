package com.projecterp.ponto.dao.classhours;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01177;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_02020;
import static org.jooq.impl.DSL.arrayAggDistinct;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.currentLocalDate;
import static org.jooq.impl.DSL.extract;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.rowNumber;
import static org.jooq.impl.DSL.select;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

/*
 * Class hours (hs_tb_02020, the Saturno "class band") and the classes of a teacher (hs_tb_01177) in the session's
 * tenant. jOOQ only; the transaction is the service's. A teacher is employee type 3 (cd_tip_catg_tb_01170).
 */
@Repository
@RequiredArgsConstructor
public class ClassHoursDAO {
    /** employee type of a teacher (hs_tb_01170.cd_tip_catg_tb_01170) */
    public static final int TEACHER_TYPE = 3;

    private final TenantDsl tenant;

    /** a stored class hour; times in minutes of the day */
    public record ClassHourRow(
            Integer id,
            Integer code,
            String description,
            int startMinute,
            int endMinute,
            Integer minutes,
            Integer lateTolerance,
            Integer earlyLeaveTolerance,
            Integer minimumPresence,
            Boolean deductsLateness,
            Boolean singleLateness,
            Boolean bonus,
            BigDecimal bonusFactor,
            Integer givenEventId,
            Integer notGivenEventId,
            Integer absenceEventId,
            Integer bonusEventId,
            Integer teacherCount) {}

    /** the values written by create/update (already validated) */
    public record ClassHourValues(
            int code,
            String description,
            boolean deductsLateness,
            boolean singleLateness,
            boolean bonus,
            BigDecimal bonusFactor,
            int startMinute,
            int endMinute,
            int minutes,
            int lateTolerance,
            int earlyLeaveTolerance,
            int minimumPresence,
            Integer givenEventId,
            Integer notGivenEventId,
            Integer absenceEventId,
            Integer bonusEventId) {}

    /** who gives a class hour from today on */
    public record TeacherRow(
            Integer personId,
            String name,
            Long badge,
            Integer[] weekDays,
            LocalDateTime first,
            LocalDateTime last,
            Integer classCount) {}

    public record LinkableRow(Integer personId, String name, Long badge, boolean teacher) {}

    public record ClassRow(
            Integer id,
            LocalDateTime date,
            Integer sequence,
            Integer classHourId,
            Integer code,
            String description,
            Integer startMinute,
            Integer endMinute) {}

    public record PersonRow(int type, String name) {}

    public boolean eventExists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01100, HS_TB_01100.PK_ID_01100.eq(id));
    }

    public boolean otherWithCode(int code, int exceptId) {
        return tenant.dsl()
                .fetchExists(HS_TB_02020, HS_TB_02020.CD_CODIGO.eq(code).and(HS_TB_02020.PK_ID_02020.ne(exceptId)));
    }

    public List<ClassHourRow> list() {
        var h = HS_TB_02020;
        var a = HS_TB_01177;
        Field<Integer> teachers = field(select(countDistinct(a.FK_ID_01170))
                .from(a)
                .where(a.FK_ID_02020.eq(h.PK_ID_02020))
                .and(a.DT_DATA_AULA.ge(currentLocalDate().cast(LocalDateTime.class))));
        return tenant.dsl()
                .select(Arrays.asList(h.fields()))
                .select(teachers.as("teachers"))
                .from(h)
                .orderBy(h.VL_PERIODOINICIAL, h.CD_CODIGO)
                .fetch(r -> new ClassHourRow(
                        r.get(h.PK_ID_02020),
                        r.get(h.CD_CODIGO),
                        r.get(h.ST_DESCRICAO),
                        r.get(h.VL_PERIODOINICIAL),
                        r.get(h.VL_PERIODOFINAL),
                        r.get(h.VL_TEMPO),
                        r.get(h.VL_TOLERANCIA_ATRASO),
                        r.get(h.VL_TOLERANCIA_SAIDA),
                        r.get(h.VL_CONSIDERAR),
                        r.get(h.CK_DESCONTA_ATRASO),
                        r.get(h.CK_ATRASO_UNICO),
                        r.get(h.CK_HABILITA_PREMIO),
                        r.get(h.VL_PREMIO_FATOR),
                        r.get(h.FK_01100_AULADADA),
                        r.get(h.FK_01100_AULANAODADA),
                        r.get(h.FK_01100_AULAFALTA),
                        r.get(h.FK_01100_AULAPERIMIO),
                        r.get("teachers", Integer.class)));
    }

    public int insert(ClassHourValues v) {
        var h = HS_TB_02020;
        return tenant.dsl()
                .insertInto(h)
                .set(h.CD_CODIGO, v.code())
                .set(h.ST_DESCRICAO, v.description())
                .set(h.CK_DESCONTA_ATRASO, v.deductsLateness())
                .set(h.CK_ATRASO_UNICO, v.singleLateness())
                .set(h.CK_HABILITA_PREMIO, v.bonus())
                .set(h.VL_PREMIO_FATOR, v.bonusFactor())
                .set(h.VL_PERIODOINICIAL, v.startMinute())
                .set(h.VL_PERIODOFINAL, v.endMinute())
                .set(h.VL_TEMPO, v.minutes())
                .set(h.VL_TOLERANCIA_ATRASO, v.lateTolerance())
                .set(h.VL_TOLERANCIA_SAIDA, v.earlyLeaveTolerance())
                .set(h.VL_CONSIDERAR, v.minimumPresence())
                .set(h.FK_01100_AULADADA, v.givenEventId())
                .set(h.FK_01100_AULANAODADA, v.notGivenEventId())
                .set(h.FK_01100_AULAFALTA, v.absenceEventId())
                .set(h.FK_01100_AULAPERIMIO, v.bonusEventId())
                .returningResult(h.PK_ID_02020)
                .fetchOne(h.PK_ID_02020);
    }

    /** rows changed (0 = not found) */
    public int update(int id, ClassHourValues v) {
        var h = HS_TB_02020;
        return tenant.dsl()
                .update(h)
                .set(h.CD_CODIGO, v.code())
                .set(h.ST_DESCRICAO, v.description())
                .set(h.CK_DESCONTA_ATRASO, v.deductsLateness())
                .set(h.CK_ATRASO_UNICO, v.singleLateness())
                .set(h.CK_HABILITA_PREMIO, v.bonus())
                .set(h.VL_PREMIO_FATOR, v.bonusFactor())
                .set(h.VL_PERIODOINICIAL, v.startMinute())
                .set(h.VL_PERIODOFINAL, v.endMinute())
                .set(h.VL_TEMPO, v.minutes())
                .set(h.VL_TOLERANCIA_ATRASO, v.lateTolerance())
                .set(h.VL_TOLERANCIA_SAIDA, v.earlyLeaveTolerance())
                .set(h.VL_CONSIDERAR, v.minimumPresence())
                .set(h.FK_01100_AULADADA, v.givenEventId())
                .set(h.FK_01100_AULANAODADA, v.notGivenEventId())
                .set(h.FK_01100_AULAFALTA, v.absenceEventId())
                .set(h.FK_01100_AULAPERIMIO, v.bonusEventId())
                .where(h.PK_ID_02020.eq(id))
                .execute();
    }

    /** classes of teachers that use the class hour */
    public int usage(int id) {
        return tenant.dsl().fetchCount(HS_TB_01177, HS_TB_01177.FK_ID_02020.eq(id));
    }

    public void delete(int id) {
        tenant.dsl()
                .deleteFrom(HS_TB_02020)
                .where(HS_TB_02020.PK_ID_02020.eq(id))
                .execute();
    }

    /* ---------- teachers of a class hour ---------- */
    public List<TeacherRow> teachers(int id, Collection<Integer> companyIds) {
        var a = HS_TB_01177;
        var p = HS_TB_01170;
        Field<Integer[]> days = arrayAggDistinct(
                extract(a.DT_DATA_AULA, DatePart.ISO_DAY_OF_WEEK).cast(Integer.class));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        days,
                        min(a.DT_DATA_AULA),
                        max(a.DT_DATA_AULA),
                        count())
                .from(a)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_ID_01170))
                .where(a.FK_ID_02020.eq(id))
                .and(a.DT_DATA_AULA.ge(currentLocalDate().cast(LocalDateTime.class)))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170)
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new TeacherRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6(), r.value7()));
    }

    /** active employees of the caller's companies, teachers first */
    public List<LinkableRow> linkablePeople(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        Field<Boolean> teacher = coalesce(p.CD_TIP_CATG_TB_01170, inline(0)).eq(inline(TEACHER_TYPE));
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, teacher)
                .from(p)
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(teacher.desc(), p.DS_NOME_HS_TB_01170)
                .fetch(r -> new LinkableRow(r.value1(), r.value2(), r.value3(), Boolean.TRUE.equals(r.value4())));
    }

    /* ---------- classes of a teacher (hs_tb_01177) ---------- */
    private static Condition between(TableField<Record, LocalDateTime> column, LocalDate from, LocalDate until) {
        return column.ge(from.atStartOfDay()).and(column.lt(until.plusDays(1).atStartOfDay()));
    }

    public List<ClassRow> classesOf(int personId, LocalDate from, LocalDate until) {
        var a = HS_TB_01177;
        var h = HS_TB_02020;
        return tenant.dsl()
                .select(
                        a.PK_TB_01177,
                        a.DT_DATA_AULA,
                        a.VL_SEQUENCIA,
                        h.PK_ID_02020,
                        h.CD_CODIGO,
                        h.ST_DESCRICAO,
                        h.VL_PERIODOINICIAL,
                        h.VL_PERIODOFINAL)
                .from(a)
                .join(h)
                .on(h.PK_ID_02020.eq(a.FK_ID_02020))
                .where(a.FK_ID_01170.eq(personId))
                .and(between(a.DT_DATA_AULA, from, until))
                .orderBy(a.DT_DATA_AULA, a.VL_SEQUENCIA)
                .fetch(r -> new ClassRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    public PersonRow person(int personId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(coalesce(p.CD_TIP_CATG_TB_01170, inline(0)), p.DS_NOME_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new PersonRow(r.value1(), r.value2()));
    }

    public void makeTeacher(int personId) {
        tenant.dsl()
                .update(HS_TB_01170)
                .set(HS_TB_01170.CD_TIP_CATG_TB_01170, TEACHER_TYPE)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .execute();
    }

    /** the class hours among the ids that exist, by start time */
    public List<Integer> existingClassHours(Collection<Integer> ids) {
        return tenant.dsl()
                .select(HS_TB_02020.PK_ID_02020)
                .from(HS_TB_02020)
                .where(HS_TB_02020.PK_ID_02020.in(ids))
                .orderBy(HS_TB_02020.VL_PERIODOINICIAL)
                .fetch(HS_TB_02020.PK_ID_02020);
    }

    public int deleteDay(int personId, LocalDate day) {
        return tenant.dsl()
                .deleteFrom(HS_TB_01177)
                .where(HS_TB_01177.FK_ID_01170.eq(personId))
                .and(between(HS_TB_01177.DT_DATA_AULA, day, day))
                .execute();
    }

    public int maxSequence(int personId, LocalDate day) {
        Integer s = tenant.dsl()
                .select(coalesce(max(HS_TB_01177.VL_SEQUENCIA), inline(0)))
                .from(HS_TB_01177)
                .where(HS_TB_01177.FK_ID_01170.eq(personId))
                .and(between(HS_TB_01177.DT_DATA_AULA, day, day))
                .fetchOne(0, Integer.class);
        return s == null ? 0 : s;
    }

    public boolean classOnDay(int personId, int classHourId, LocalDate day) {
        return tenant.dsl()
                .fetchExists(
                        HS_TB_01177,
                        HS_TB_01177
                                .FK_ID_01170
                                .eq(personId)
                                .and(HS_TB_01177.FK_ID_02020.eq(classHourId))
                                .and(between(HS_TB_01177.DT_DATA_AULA, day, day)));
    }

    public void insertClass(int personId, int classHourId, LocalDate day, int sequence) {
        tenant.dsl()
                .insertInto(HS_TB_01177)
                .set(HS_TB_01177.FK_ID_01170, personId)
                .set(HS_TB_01177.FK_ID_02020, classHourId)
                .set(HS_TB_01177.DT_DATA_AULA, day.atStartOfDay())
                .set(HS_TB_01177.VL_SEQUENCIA, sequence)
                .execute();
    }

    /** renumbers the day's sequence by class start time (the calculation walks the classes by vl_sequencia) */
    public void reorderDay(int personId, LocalDate day) {
        var a2 = HS_TB_01177.as("a2");
        var h = HS_TB_02020.as("h");
        var o = select(
                        a2.PK_TB_01177.as("id"),
                        rowNumber()
                                .over()
                                .orderBy(h.VL_PERIODOINICIAL, a2.PK_TB_01177)
                                .cast(Integer.class)
                                .as("rn"))
                .from(a2)
                .join(h)
                .on(h.PK_ID_02020.eq(a2.FK_ID_02020))
                .where(a2.FK_ID_01170.eq(personId))
                .and(a2.DT_DATA_AULA.ge(day.atStartOfDay()))
                .and(a2.DT_DATA_AULA.lt(day.plusDays(1).atStartOfDay()))
                .asTable("o");
        tenant.dsl()
                .update(HS_TB_01177)
                .set(HS_TB_01177.VL_SEQUENCIA, o.field("rn", Integer.class))
                .from(o)
                .where(HS_TB_01177.PK_TB_01177.eq(o.field("id", Integer.class)))
                .execute();
    }

    public int deleteClass(int personId, int id) {
        return tenant.dsl()
                .deleteFrom(HS_TB_01177)
                .where(HS_TB_01177.FK_ID_01170.eq(personId))
                .and(HS_TB_01177.PK_TB_01177.eq(id))
                .execute();
    }

    /** the classes of a period; classHourId = only the classes of that class hour (unlinking the teacher) */
    public int deletePeriod(int personId, LocalDate from, LocalDate until, Integer classHourId) {
        return tenant.dsl()
                .deleteFrom(HS_TB_01177)
                .where(HS_TB_01177.FK_ID_01170.eq(personId))
                .and(between(HS_TB_01177.DT_DATA_AULA, from, until))
                .and(classHourId == null ? org.jooq.impl.DSL.noCondition() : HS_TB_01177.FK_ID_02020.eq(classHourId))
                .execute();
    }
}

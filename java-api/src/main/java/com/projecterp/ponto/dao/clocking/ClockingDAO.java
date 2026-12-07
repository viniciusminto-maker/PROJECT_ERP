package com.projecterp.ponto.dao.clocking;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01180;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01321;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.LOC_BATIDAS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.NR1_EMPRESAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.function;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.clocking.RawPunchDTO;
import com.projecterp.ponto.enums.PunchType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * The punch of the REP-P (raw punch hs_tb_01311 with the NSR of the series, import into hs_tb_01310), the simple time
 * mirror, the faces of the recognition and of the offline app, the app punch GPS (loc_batidas_api) and the receipt CPF.
 * jOOQ only; the transactions (short ones, in two steps) are the service's.
 */
@Repository
@RequiredArgsConstructor
public class ClockingDAO {
    /** a punch is the same punch when it is within this many seconds of the one already saved */
    public static final int DUPLICATE_WINDOW_SECONDS = 60;

    /** activity of a new punch row (normal day) */
    private static final int NORMAL_DAY = 1;

    private final TenantDsl tenant;

    /** who punches: PIS, CPF digits, name and the double bond flag */
    public record PunchPersonRow(Long pis, String cpf, String name, boolean doubleBond) {}

    /** a punch already saved near the time, with the seconds between the two */
    public record RecentPunchRow(RawPunchDTO punch, long seconds) {}

    /** the planned times of one weekday (minutes) */
    public record WeekdayPlan(Integer entry1, Integer exit1, Integer entry2, Integer exit2) {}

    /** a punch row of the simple mirror */
    public record MirrorPunchRow(
            long id,
            LocalDateTime punchTime,
            LocalDate day,
            Integer activity,
            String type,
            Integer justificationId,
            Boolean deleted,
            int rollover) {}

    /** an allowance of the simple mirror (id = creation time) */
    public record MirrorAllowanceRow(
            LocalDateTime id,
            LocalDate day,
            Integer justificationId,
            LocalDateTime date,
            Integer total,
            String reason) {}

    /** an active employee */
    public record EmployeeRow(Integer id, String name, Long badge, String payrollCode) {}

    /** a registered face for the recognition */
    public record FaceRow(
            String employeeId, String descriptor, Long badge, String name, String cpf, boolean doubleBond) {}

    /** a face for the offline app */
    public record SyncFaceRow(
            Integer employeeId,
            String name,
            Long badge,
            String payrollCode,
            String image,
            String descriptor,
            Integer baseSamples,
            String cpf,
            boolean dismissed,
            boolean doubleBond) {}

    /** an active bond with its company, job, CNPJ, CPF digits, double bond and NR-1 flags */
    public record LinkRow(
            Integer employeeId,
            String name,
            String payrollCode,
            Long badge,
            Integer companyId,
            String company,
            String jobTitle,
            String cnpj,
            String cpf,
            boolean doubleBond,
            boolean nr1) {}

    /** an app punch already received: NSR and series */
    public record AppPunchRow(String nsr, String serial) {}

    /** name, company and CPF of an employee */
    public record PersonRow(String name, Integer companyId, String cpf) {}

    /* ------------------------------------------------------------------ punch (REP-P) */

    public PunchPersonRow punchPerson(int employeeId) {
        var p = HS_TB_01170;
        var f = HS_TB_01175;
        return tenant.dsl()
                .select(
                        p.NM_PIS_HS_TB_01170,
                        f.DS_CPF_NUMERO,
                        p.DS_NOME_HS_TB_01170,
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)))
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(r -> new PunchPersonRow(
                        r.value1(), digits(r.value2()), r.value3(), Boolean.TRUE.equals(r.value4())));
    }

    /** transaction lock of the NSR of a series (pg_advisory_xact_lock(hashtext('nsr:' || series))) */
    public void lockSerial(String serial) {
        Field<Integer> hash =
                function(name("hashtext"), Integer.class, inline("nsr:").concat(val(serial)));
        tenant.dsl()
                .select(function(name("pg_advisory_xact_lock"), Object.class, hash))
                .fetch();
    }

    /** the database time, to the second */
    public LocalDateTime now() {
        LocalDateTime t = tenant.dsl().select(currentLocalDateTime()).fetchOne(0, LocalDateTime.class);
        return t == null ? null : t.truncatedTo(ChronoUnit.SECONDS);
    }

    /** a punch of the employee in the series within 60 s of the time (the latest) */
    public RecentPunchRow recentPunch(int employeeId, String serial, LocalDateTime at) {
        var t = HS_TB_01310;
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(m.fields())
                .from(t)
                .join(m)
                .on(m.NM_SER_TB_01311.eq(t.NM_SER_01310).and(m.NM_NSR_TB_01311.eq(t.NM_NSR_01310)))
                .where(t.FK_FUNC_01170.eq(employeeId))
                .and(t.NM_SER_01310.eq(serial))
                .and(t.CK_EXCL_01310.isFalse())
                .and(m.DT_MARC_TB_01311.between(
                        at.minusSeconds(DUPLICATE_WINDOW_SECONDS), at.plusSeconds(DUPLICATE_WINDOW_SECONDS)))
                .orderBy(m.DT_MARC_TB_01311.desc())
                .limit(1)
                .fetchOptional(r -> {
                    RawPunchDTO p = raw(r);
                    return new RecentPunchRow(p, ChronoUnit.SECONDS.between(p.punchTime(), at));
                })
                .orElse(null);
    }

    /** next NSR of a series without REP-P (highest saved + 1) */
    public long nextNsr(String serial) {
        var m = HS_TB_01311;
        Long n = tenant.dsl()
                .select(coalesce(max(m.NM_NSR_TB_01311.cast(SQLDataType.BIGINT)), inline(0L))
                        .plus(1))
                .from(m)
                .where(m.NM_SER_TB_01311.eq(serial))
                .fetchOne(0, Long.class);
        return n == null ? 1 : n;
    }

    /** writes the raw punch (not imported yet) and returns it */
    public RawPunchDTO insertRaw(
            String nsr,
            String serial,
            Long pis,
            String cpf,
            LocalDateTime punchTime,
            String manufacturer,
            String model,
            LocalDateTime recordedAt) {
        var m = HS_TB_01311;
        return tenant.dsl()
                .insertInto(m)
                .set(m.NM_NSR_TB_01311, nsr)
                .set(m.NM_SER_TB_01311, serial)
                .set(m.NM_PIS_TB_01311, pis)
                .set(m.CPF, cpf)
                .set(m.NM_CPF, cpf)
                .set(m.DT_MARC_TB_01311, punchTime)
                .set(m.DS_FABR_TB_01311, manufacturer)
                .set(m.DS_MODE_TB_01311, model)
                .set(m.DT_GRAV_TB_01311, recordedAt != null ? val(recordedAt) : currentLocalDateTime())
                .set(m.DT_STATUS_IMPORT, false)
                .returning(m.fields())
                .fetchOne(ClockingDAO::raw);
    }

    /** the punch is already in hs_tb_01310 for the employee? */
    public boolean imported(int employeeId, String serial, String nsr) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .fetchExists(
                        t,
                        t.FK_FUNC_01170
                                .eq(employeeId)
                                .and(t.NM_SER_01310.eq(serial))
                                .and(t.NM_NSR_01310.eq(nsr)));
    }

    /** puts the punch straight into hs_tb_01310 (original punch of a normal day) */
    public void insertPunch(int employeeId, String nsr, String serial, LocalDateTime punchTime) {
        var t = HS_TB_01310;
        tenant.dsl()
                .insertInto(t)
                .set(t.FK_FUNC_01170, employeeId)
                .set(t.CD_REL_01310, 0)
                .set(t.NM_NSR_01310, nsr)
                .set(t.NM_SER_01310, serial)
                .set(t.DT_DTM_01310, punchTime)
                .set(t.DT_DATA_01310, punchTime.toLocalDate().atStartOfDay())
                .set(t.CD_DSM_01310, punchTime.getDayOfWeek().getValue() % 7)
                .set(t.CD_ATV_01310, NORMAL_DAY)
                .set(t.ST_TIP_01310, PunchType.ORIGINAL.value())
                .set(t.CK_EXCL_01310, false)
                .set(t.DT_CRIACAO, currentLocalDateTime())
                .execute();
    }

    /* ------------------------------------------------------------------ simple mirror */

    /** the planned times of the employee's schedule, Sunday first (empty list without schedule) */
    public List<WeekdayPlan> schedule(int employeeId) {
        var p = HS_TB_01170;
        var h = HS_TB_01140;
        List<List<TableField<Record, Integer>>> days = List.of(
                List.of(h.CD_DOM_ENTRADA, h.CD_DOM_SAIDAREFEICAO, h.CD_DOM_ENTRADAREFEICAO, h.CD_DOM_SAIDA),
                List.of(h.CD_SEG_ENTRADA, h.CD_SEG_SAIDAREFEICAO, h.CD_SEG_ENTRADAREFEICAO, h.CD_SEG_SAIDA),
                List.of(h.CD_TER_ENTRADA, h.CD_TER_SAIDAREFEICAO, h.CD_TER_ENTRADAREFEICAO, h.CD_TER_SAIDA),
                List.of(h.CD_QUA_ENTRADA, h.CD_QUA_SAIDAREFEICAO, h.CD_QUA_ENTRADAREFEICAO, h.CD_QUA_SAIDA),
                List.of(h.CD_QUI_ENTRADA, h.CD_QUI_SAIDAREFEICAO, h.CD_QUI_ENTRADAREFEICAO, h.CD_QUI_SAIDA),
                List.of(h.CD_SEX_ENTRADA, h.CD_SEX_SAIDAREFEICAO, h.CD_SEX_ENTRADAREFEICAO, h.CD_SEX_SAIDA),
                List.of(h.CD_SAB_ENTRADA, h.CD_SAB_SAIDAREFEICAO, h.CD_SAB_ENTRADAREFEICAO, h.CD_SAB_SAIDA));
        List<Field<?>> fields = new java.util.ArrayList<>();
        fields.add(h.PK_ID_01140);
        days.forEach(fields::addAll);
        Record r = tenant.dsl()
                .select(fields)
                .from(p)
                .leftJoin(h)
                .on(h.PK_ID_01140.eq(p.FK_HOR_HS_TB_01140))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne();
        if (r == null || r.get(h.PK_ID_01140) == null) return List.of();
        return days.stream()
                .map(d -> new WeekdayPlan(r.get(d.get(0)), r.get(d.get(1)), r.get(d.get(2)), r.get(d.get(3))))
                .toList();
    }

    /** punch rows from a day on, by day (newest first) and time */
    public List<MirrorPunchRow> punchesSince(int employeeId, LocalDateTime since) {
        var t = HS_TB_01310;
        return mirrorPunches(t.FK_FUNC_01170.eq(employeeId).and(t.DT_DATA_01310.ge(since)), true);
    }

    /** punch rows of one day, by time */
    public List<MirrorPunchRow> punchesOfDay(int employeeId, LocalDate day) {
        var t = HS_TB_01310;
        return mirrorPunches(t.FK_FUNC_01170.eq(employeeId).and(dayIn(t.DT_DATA_01310, day, day)), false);
    }

    /** punch rows of a period, by day and time */
    public List<MirrorPunchRow> punchesOfPeriod(int employeeId, LocalDate start, LocalDate end) {
        var t = HS_TB_01310;
        return mirrorPunches(t.FK_FUNC_01170.eq(employeeId).and(dayIn(t.DT_DATA_01310, start, end)), false);
    }

    private List<MirrorPunchRow> mirrorPunches(Condition where, boolean newestDayFirst) {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(
                        t.PK_ID_01310,
                        t.DT_DTM_01310,
                        t.DT_DATA_01310,
                        t.CD_ATV_01310,
                        t.ST_TIP_01310,
                        t.FK_JUST_01310,
                        t.CK_EXCL_01310,
                        coalesce(t.ID_PARAMETRO_DIA, inline(0)))
                .from(t)
                .where(where)
                .orderBy(newestDayFirst ? t.DT_DATA_01310.desc() : t.DT_DATA_01310.asc(), t.DT_DTM_01310.asc())
                .fetch(r -> new MirrorPunchRow(
                        r.value1(),
                        r.value2(),
                        r.value3() == null ? null : r.value3().toLocalDate(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8() == null ? 0 : r.value8()));
    }

    public List<MirrorAllowanceRow> allowancesSince(int employeeId, LocalDateTime since) {
        var a = HS_TB_01321;
        return mirrorAllowances(a.FK_FUNC_TB_01321.eq(employeeId).and(a.DT_MARC_TB_01321.ge(since)));
    }

    public List<MirrorAllowanceRow> allowancesOfDay(int employeeId, LocalDate day) {
        var a = HS_TB_01321;
        return mirrorAllowances(a.FK_FUNC_TB_01321.eq(employeeId).and(dayIn(a.DT_MARC_TB_01321, day, day)));
    }

    public List<MirrorAllowanceRow> allowancesOfPeriod(int employeeId, LocalDate start, LocalDate end) {
        var a = HS_TB_01321;
        return mirrorAllowances(a.FK_FUNC_TB_01321.eq(employeeId).and(dayIn(a.DT_MARC_TB_01321, start, end)));
    }

    private List<MirrorAllowanceRow> mirrorAllowances(Condition where) {
        var a = HS_TB_01321;
        var j = HS_TB_01180;
        return tenant.dsl()
                .select(a.DT_CRIACAO, a.DT_MARC_TB_01321, a.FK_MOTV_TB_01180, a.CD_TOTAL_TB_01321, j.DS_DESC_01180)
                .from(a)
                .leftJoin(j)
                .on(j.PK_ID_HS_TB_01180.eq(a.FK_MOTV_TB_01180))
                .where(where)
                .orderBy(a.DT_MARC_TB_01321)
                .fetch(r -> new MirrorAllowanceRow(
                        r.value1(),
                        r.value2() == null ? null : r.value2().toLocalDate(),
                        r.value3(),
                        r.value2(),
                        r.value4(),
                        r.value5()));
    }

    /** active employees of the companies (null = all), by name */
    public List<EmployeeRow> activeEmployees(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, p.NM_CODF_HS_TB_01170)
                .from(p)
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new EmployeeRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /* ------------------------------------------------------------------ faces */

    /** registered faces of the companies the caller reaches (null = all) */
    public List<FaceRow> faces(Collection<Integer> companyIds) {
        var f = FACES;
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(
                        f.FK_ID_HS_TB_01170,
                        f.FACE_DESCRIPTOR,
                        p.NM_CODCH_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        d.DS_CPF_NUMERO,
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)))
                .from(f)
                .join(p)
                .on(PersonConditions.personKey(p.PK_ID_HS_TB_01170).eq(f.FK_ID_HS_TB_01170))
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(f.FACE_DESCRIPTOR.isNotNull())
                .and(PersonConditions.companyScope(p, companyIds))
                .fetch(r -> new FaceRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5() == null
                                ? null
                                : r.value5().replace(",", "").replace(".", "").replace("-", ""),
                        Boolean.TRUE.equals(r.value6())));
    }

    /** faces with photo for the offline app: not deleted, of the companies (null = all), registered since (null = all) */
    public List<SyncFaceRow> syncFaces(LocalDateTime since, Collection<Integer> companyIds) {
        var f = FACES;
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        f.IMG_BS_64,
                        f.FACE_DESCRIPTOR,
                        f.NM_AMOSTRAS_BASE,
                        d.DS_CPF_NUMERO,
                        coalesce(p.CK_DESL_01170, inline(false)),
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)))
                .from(p)
                .join(f)
                .on(f.FK_ID_HS_TB_01170.eq(PersonConditions.personKey(p.PK_ID_HS_TB_01170)))
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(f.FACE_DESCRIPTOR.isNotNull())
                .and(f.IMG_BS_64.isNotNull())
                .and(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(since == null ? DSL.noCondition() : f.DT_CADASTRO.isNull().or(f.DT_CADASTRO.ge(since)))
                .and(PersonConditions.companyScope(p, companyIds))
                .fetch(r -> new SyncFaceRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        digits(r.value8()),
                        Boolean.TRUE.equals(r.value9()),
                        Boolean.TRUE.equals(r.value10())));
    }

    /** every active bond with company, job, CNPJ, CPF and the NR-1 flag of the company */
    public List<LinkRow> activeLinks() {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        var e = HS_TB_01050;
        var c = HS_TB_01160;
        var n = NR1_EMPRESAS_API;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        coalesce(nullif(e.DS_NM_TB_01050, ""), e.DS_RZ_TB_01050),
                        c.DS_DESC_01160,
                        e.DS_CNPJ_TB_01050,
                        d.DS_CPF_NUMERO,
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)),
                        coalesce(n.CK_ATIVO, inline(false)))
                .from(p)
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(n)
                .on(n.FK_EMPRESA.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .fetch(r -> new LinkRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        cnpj(r.value8()),
                        digits(r.value9()),
                        Boolean.TRUE.equals(r.value10()),
                        Boolean.TRUE.equals(r.value11())));
    }

    /** the CPF digits (registration field) of an employee, and whether he has a double bond */
    public PunchPersonRow cpfOf(int employeeId) {
        return punchPerson(employeeId);
    }

    /** active employees of the companies (null = all) whose CPF (last 11 digits) is one of the keys or the id */
    public List<LinkRow> activeLinksOf(int employeeId, String cpfKey, Collection<Integer> companyIds) {
        return activeLinks().stream()
                .filter(l -> companyIds == null || companyIds.contains(l.companyId()))
                .filter(l -> l.employeeId() == employeeId
                        || cpfKey != null && l.doubleBond() && cpfKey.equals(last11(l.cpf())))
                .toList();
    }

    /* ------------------------------------------------------------------ app */

    public AppPunchRow appPunchBySerial(String appSerial) {
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(m.NM_NSR_TB_01311, m.NM_SER_TB_01311)
                .from(m)
                .where(m.DS_MODE_TB_01311.eq(appSerial).or(m.NM_SER_TB_01311.eq(appSerial)))
                .limit(1)
                .fetchOptional(r -> new AppPunchRow(r.value1(), r.value2()))
                .orElse(null);
    }

    public PersonRow person(int employeeId) {
        var p = HS_TB_01170;
        var f = HS_TB_01175;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170, p.FK_EMPR_HS_TB_01170, f.DS_CPF_NUMERO)
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(r -> new PersonRow(r.value1(), r.value2(), digits(r.value3())));
    }

    /** GPS of an app punch (one per app series) */
    public void insertLocation(
            String appSerial, int employeeId, LocalDateTime punchTime, double lat, double lng, Double accuracy) {
        var l = LOC_BATIDAS_API;
        tenant.dsl()
                .insertInto(l)
                .set(l.DS_SERIE, appSerial)
                .set(l.FK_PESSOA, employeeId)
                .set(l.DT_MARC, punchTime)
                .set(l.NM_LAT, lat)
                .set(l.NM_LNG, lng)
                .set(l.NM_PRECISAO, accuracy == null ? null : accuracy.floatValue())
                .onConflict(l.DS_SERIE)
                .doNothing()
                .execute();
    }

    /* ------------------------------------------------------------------ helpers */

    private static RawPunchDTO raw(Record r) {
        var m = HS_TB_01311;
        return new RawPunchDTO(
                r.get(m.PK_ID_TB_01311),
                r.get(m.NM_NSR_TB_01311),
                r.get(m.NM_SER_TB_01311),
                r.get(m.NM_PIS_TB_01311),
                r.get(m.CPF),
                r.get(m.DT_MARC_TB_01311),
                r.get(m.DS_FABR_TB_01311),
                r.get(m.DS_MODE_TB_01311),
                r.get(m.DT_GRAV_TB_01311),
                r.get(m.DT_STATUS_IMPORT));
    }

    private static Condition dayIn(Field<LocalDateTime> f, LocalDate start, LocalDate end) {
        return f.ge(start.atStartOfDay()).and(f.lt(end.plusDays(1).atStartOfDay()));
    }

    private static String digits(String v) {
        return v == null ? "" : v.replaceAll("\\D", "");
    }

    private static String cnpj(String v) {
        String c = v == null ? "" : v.toUpperCase(java.util.Locale.ROOT).replaceAll("[^0-9A-Z]", "");
        return c.isEmpty() ? null : c;
    }

    private static String last11(String digits) {
        return digits.length() > 11 ? digits.substring(digits.length() - 11) : digits;
    }
}

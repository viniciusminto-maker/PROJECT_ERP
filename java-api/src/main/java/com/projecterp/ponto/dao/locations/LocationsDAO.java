package com.projecterp.ponto.dao.locations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.CERCA_LOCAIS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.DOC_ASSINATURAS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.DOC_DOCUMENTOS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.LOC_BATIDAS_API;
import static org.jooq.impl.DSL.asin;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.cos;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.lateral;
import static org.jooq.impl.DSL.least;
import static org.jooq.impl.DSL.localDateTimeAdd;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.position;
import static org.jooq.impl.DSL.power;
import static org.jooq.impl.DSL.rad;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.sin;
import static org.jooq.impl.DSL.sqrt;
import static org.jooq.impl.DSL.translate;
import static org.jooq.impl.DSL.trueCondition;
import static org.jooq.impl.DSL.trunc;
import static org.jooq.impl.DSL.upper;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.model.Geofence;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * Where each employee punched (GPS of the app, loc_batidas_api), the virtual fences (cerca_locais_api) and the signed
 * documents with a position (doc_assinaturas_api), in the session's tenant. The tables come from the Flyway migration
 * db/base/V5 (no existence checks at request time any more). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class LocationsDAO {
    /** stored status of a signed signature (doc_assinaturas_api.ds_status) */
    private static final String SIGNED = "assinado";

    /** the list answers at most this many employees */
    private static final int MAX_EMPLOYEES = 1000;

    private static final String ACCENTED = "ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇ";
    private static final String PLAIN = "AAAAAEEEEIIIIOOOOOUUUUC";

    private final TenantDsl tenant;

    public record FenceRow(Integer id, Double lat, Double lng, Long radius, String name, Boolean active) {}

    public record PositionRow(Double lat, Double lng, Float accuracy, LocalDateTime at) {}

    public record PointRow(LocalDateTime at, String type, String clock, Double lat, Double lng, Float accuracy) {}

    public record NamedRow(Integer id, String name) {}

    public record PersonRow(
            Integer personId,
            String name,
            Long badge,
            String payrollCode,
            Integer companyId,
            String company,
            String department) {}

    public record EmployeeRow(
            Integer personId,
            String name,
            Long badge,
            String payrollCode,
            String company,
            String department,
            Integer punches,
            Integer withLocation,
            Integer outside,
            LocalDateTime lastPunch,
            Boolean hasFence) {}

    public record SignatureRow(LocalDateTime at, String title, String position) {}

    /** the filters of the employee list */
    public record ListFilter(
            LocalDate from,
            LocalDate until,
            Collection<Integer> companyIds,
            String query,
            Integer companyId,
            Integer departmentId,
            boolean onlyOutside) {}

    /* ---------------- fences ---------------- */
    /** every fence of the employee (active first) */
    public List<FenceRow> fences(int personId) {
        var c = CERCA_LOCAIS_API;
        return tenant.dsl()
                .select(c.PK_ID, c.NM_LAT, c.NM_LNG, c.NM_RAIO, c.DS_NOME, c.CK_ATIVO)
                .from(c)
                .where(c.FK_PESSOA.eq(personId))
                .orderBy(c.CK_ATIVO.desc(), c.PK_ID)
                .fetch(r -> new FenceRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    /** rows changed (0 = the fence is not this employee's or does not exist) */
    public int updateFence(int id, int personId, Geofence.Fence f, boolean active, String by) {
        var c = CERCA_LOCAIS_API;
        return tenant.dsl()
                .update(c)
                .set(c.NM_LAT, f.lat())
                .set(c.NM_LNG, f.lng())
                .set(c.NM_RAIO, f.radius())
                .set(c.DS_NOME, f.name())
                .set(c.CK_ATIVO, active)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, by)
                .where(c.PK_ID.eq(id))
                .and(c.FK_PESSOA.eq(personId))
                .execute();
    }

    public void insertFence(int personId, Geofence.Fence f, boolean active, String by) {
        var c = CERCA_LOCAIS_API;
        tenant.dsl()
                .insertInto(c)
                .set(c.FK_PESSOA, personId)
                .set(c.NM_LAT, f.lat())
                .set(c.NM_LNG, f.lng())
                .set(c.NM_RAIO, f.radius())
                .set(c.DS_NOME, f.name())
                .set(c.CK_ATIVO, active)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, by)
                .execute();
    }

    /** deactivates one fence (id) or every fence of the employee (id null) */
    public void deactivateFences(int personId, Integer id, String by) {
        var c = CERCA_LOCAIS_API;
        tenant.dsl()
                .update(c)
                .set(c.CK_ATIVO, false)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, by)
                .where(c.FK_PESSOA.eq(personId))
                .and(id == null ? noCondition() : c.PK_ID.eq(id))
                .execute();
    }

    /* ---------------- persons, filters ---------------- */
    public PersonRow person(int personId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        HS_TB_01050.DS_RZ_TB_01050,
                        HS_TB_01060.DS_DES_TB_01060)
                .from(p)
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(HS_TB_01060)
                .on(HS_TB_01060.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new PersonRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6(), r.value7()));
    }

    public List<NamedRow> companies(Collection<Integer> companyIds) {
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(e.PK_ID_TB_01050, e.DS_RZ_TB_01050)
                .from(e)
                .where(companyIds == null ? noCondition() : e.PK_ID_TB_01050.in(companyIds))
                .orderBy(e.DS_RZ_TB_01050)
                .fetch(r -> new NamedRow(r.value1(), r.value2()));
    }

    public List<NamedRow> departments() {
        var d = HS_TB_01060;
        return tenant.dsl()
                .select(d.PK_ID_TB_01060, d.DS_DES_TB_01060)
                .from(d)
                .orderBy(d.DS_DES_TB_01060)
                .fetch(r -> new NamedRow(r.value1(), r.value2()));
    }

    /* ---------------- punches with position ---------------- */
    /** the position stored for the punch's minute (GPS of the app), as a lateral subquery of hs_tb_01310 */
    private static org.jooq.Table<?> positionOf(Field<Integer> person, Field<LocalDateTime> punchTime) {
        var l = LOC_BATIDAS_API.as("l");
        Field<LocalDateTime> minute = trunc(punchTime, DatePart.MINUTE);
        return lateral(select(l.NM_LAT, l.NM_LNG, l.NM_PRECISAO)
                        .from(l)
                        .where(l.FK_PESSOA.eq(person))
                        .and(l.DT_MARC.ge(minute))
                        .and(l.DT_MARC.lt(localDateTimeAdd(minute, 1, DatePart.MINUTE)))
                        .limit(1))
                .as("pos");
    }

    private static Condition periodOf(LocalDate from, LocalDate until) {
        return HS_TB_01310
                .DT_DATA_01310
                .between(from.atStartOfDay(), until.atStartOfDay())
                .and(coalesce(HS_TB_01310.CK_EXCL_01310, inline(false)).isFalse());
    }

    /** haversine distance (meters) between a position and the center of the fence c */
    private static Field<BigDecimal> distance(
            Field<Double> lat, Field<Double> lng, com.projecterp.ponto.jooq.entities.tenant.tables.CercaLocaisApi c) {
        Field<BigDecimal> h = power(sin(rad(lat.minus(c.NM_LAT)).div(inline(2))), inline(2))
                .plus(cos(rad(c.NM_LAT))
                        .times(cos(rad(lat)))
                        .times(power(sin(rad(lng.minus(c.NM_LNG)).div(inline(2))), inline(2))));
        return inline(BigDecimal.valueOf(2 * Geofence.EARTH_RADIUS_M))
                .times(asin(least(inline(BigDecimal.ONE), sqrt(h))));
    }

    /** up to 1000 employees with punches in the period: counts, outside every active fence, last punch */
    public List<EmployeeRow> employees(ListFilter f) {
        var t = HS_TB_01310;
        var pos = positionOf(t.FK_FUNC_01170, t.DT_DTM_01310);
        Field<Double> lat = pos.field("nm_lat", Double.class);
        Field<Double> lng = pos.field("nm_lng", Double.class);
        Field<Float> accuracy = pos.field("nm_precisao", Float.class);
        var c = CERCA_LOCAIS_API.as("c");
        Condition activeFence = c.FK_PESSOA.eq(t.FK_FUNC_01170).and(c.CK_ATIVO.isTrue());
        Condition outsideAll = lat.isNotNull()
                .and(exists(selectOne().from(c).where(activeFence)))
                .and(notExists(selectOne()
                        .from(c)
                        .where(activeFence)
                        .and(distance(lat, lng, c)
                                .minus(coalesce(accuracy, inline(0f)))
                                .le(c.NM_RAIO.coerce(BigDecimal.class)))));
        var m = select(
                        t.FK_FUNC_01170.as("pk"),
                        count().as("punches"),
                        count(lat).as("with_location"),
                        count().filterWhere(outsideAll).as("outside"),
                        max(t.DT_DTM_01310).as("last_punch"))
                .from(t)
                .leftJoin(pos)
                .on(trueCondition())
                .where(periodOf(f.from(), f.until()))
                .groupBy(t.FK_FUNC_01170)
                .asTable("m");
        Field<Integer> mPk = m.field("pk", Integer.class);
        Field<Integer> mPunches = m.field("punches", Integer.class);
        Field<Integer> mWith = m.field("with_location", Integer.class);
        Field<Integer> mOutside = m.field("outside", Integer.class);
        Field<LocalDateTime> mLast = m.field("last_punch", LocalDateTime.class);
        var p = HS_TB_01170;
        var fc = CERCA_LOCAIS_API.as("fc");
        Field<Boolean> hasFence = field(exists(
                selectOne().from(fc).where(fc.FK_PESSOA.eq(p.PK_ID_HS_TB_01170)).and(fc.CK_ATIVO.isTrue())));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        HS_TB_01050.DS_RZ_TB_01050,
                        HS_TB_01060.DS_DES_TB_01060,
                        mPunches,
                        mWith,
                        mOutside,
                        mLast,
                        hasFence)
                .from(m)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(mPk))
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(HS_TB_01060)
                .on(HS_TB_01060.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .where(filters(f))
                .and(f.onlyOutside() ? mOutside.gt(0) : noCondition())
                .orderBy(mOutside.desc(), mWith.gt(0).desc(), p.DS_NOME_HS_TB_01170)
                .limit(MAX_EMPLOYEES)
                .fetch(r -> new EmployeeRow(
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
                        r.value11()));
    }

    /** company scope, name/badge/payroll code search, company and department */
    private static Condition filters(ListFilter f) {
        var p = HS_TB_01170;
        Condition w = PersonConditions.companyScope(p, f.companyIds());
        String q = f.query() == null ? "" : f.query().trim();
        if (!q.isEmpty()) {
            if (q.matches("[0-9]+"))
                w = w.and(p.NM_CODCH_HS_TB_01170
                        .cast(String.class)
                        .eq(q)
                        .or(p.NM_CODF_HS_TB_01170.cast(String.class).eq(q)));
            else
                w = w.and(
                        position(unaccented(p.DS_NOME_HS_TB_01170), DSL.val(q)).gt(0));
        }
        if (f.companyId() != null) w = w.and(p.FK_EMPR_HS_TB_01170.eq(f.companyId()));
        if (f.departmentId() != null) w = w.and(p.FK_DPT_HS_TB_01170.eq(f.departmentId()));
        return w;
    }

    /** upper case without the accents the names use (the value searched is normalized the same way by the service) */
    private static Field<String> unaccented(Field<String> name) {
        return translate(
                upper(name.cast(String.class).collate(DSL.collation(DSL.quotedName("C")))),
                inline(ACCENTED),
                inline(PLAIN));
    }

    /** the employee's punches of the period with the position of each one (when there is) */
    public List<PointRow> personPoints(int personId, LocalDate from, LocalDate until) {
        var t = HS_TB_01310;
        var pos = positionOf(t.FK_FUNC_01170, t.DT_DTM_01310);
        return tenant.dsl()
                .select(
                        t.DT_DTM_01310,
                        t.ST_TIP_01310,
                        t.NM_SER_01310,
                        pos.field("nm_lat", Double.class),
                        pos.field("nm_lng", Double.class),
                        pos.field("nm_precisao", Float.class))
                .from(t)
                .leftJoin(pos)
                .on(trueCondition())
                .where(t.FK_FUNC_01170.eq(personId))
                .and(periodOf(from, until))
                .orderBy(t.DT_DTM_01310)
                .fetch(r -> new PointRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }

    /** the last known position of the employee; null when there is none */
    public PositionRow lastLocation(int personId) {
        var l = LOC_BATIDAS_API;
        return tenant.dsl()
                .select(l.NM_LAT, l.NM_LNG, l.NM_PRECISAO, l.DT_MARC)
                .from(l)
                .where(l.FK_PESSOA.eq(personId))
                .orderBy(l.DT_MARC.desc().nullsLast())
                .limit(1)
                .fetchOne(r -> new PositionRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the documents the employee signed in the period, with the position text of the signature */
    public List<SignatureRow> signatures(int personId, LocalDate from, LocalDate until) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        return tenant.dsl()
                .select(a.DT_ASSINADO, d.DS_TITULO, a.DS_GEO)
                .from(a)
                .join(d)
                .on(d.PK_ID.eq(a.FK_DOC))
                .where(a.FK_PESSOA.eq(personId))
                .and(a.DS_STATUS.eq(SIGNED))
                .and(a.DT_ASSINADO.ge(from.atStartOfDay()))
                .and(a.DT_ASSINADO.lt(until.plusDays(1).atStartOfDay()))
                .orderBy(a.DT_ASSINADO)
                .fetch(r -> new SignatureRow(r.value1(), r.value2(), r.value3()));
    }
}

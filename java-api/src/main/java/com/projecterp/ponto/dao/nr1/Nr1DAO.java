package com.projecterp.ponto.dao.nr1;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACE_NR1_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.NR1_ATIVACOES_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.NR1_EMPRESAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.localDateTimeSub;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.nr1.Nr1CompanyDTO;
import com.projecterp.ponto.utils.Constants;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.DatePart;
import org.jooq.JSONB;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * NR-1 in the session's tenant: the key per company (nr1_empresas_api), the activation acknowledgements
 * (nr1_ativacoes_api, append only) and the readings (face_nr1_api, numbers only, never the photo). jOOQ only; the
 * static methods take the DSLContext so the all-tenants settings screen (Nr1KeysDAO) runs the very same statements on
 * another tenant.
 */
@Repository
@RequiredArgsConstructor
public class Nr1DAO {
    private final TenantDsl tenant;

    /** a stored reading as it comes from the table */
    public record ReadingRow(
            String serial,
            Integer personId,
            LocalDateTime takenAt,
            String source,
            Float serenity,
            Float sadness,
            Float tension,
            Float fatigue,
            Float stress,
            String json) {}

    /** a reading to store; when null = now (database time) */
    public record NewReading(
            String serial,
            int personId,
            LocalDateTime when,
            String source,
            Double serenity,
            Double sadness,
            Double tension,
            Double fatigue,
            Double stress,
            String json) {}

    /** what the insert returned */
    public record SavedReading(Integer id, LocalDateTime punchedAt) {}

    /** an acknowledgement of who switched the NR-1 on/off (immutable row) */
    public record Acknowledgement(
            LocalDateTime when,
            String tenant,
            int companyId,
            boolean active,
            String login,
            String name,
            String cpf,
            String legalBasis,
            String termVersion,
            String term,
            String hash,
            String ip) {}

    /** a person of the monitor with company, department and job title */
    public record PersonRow(
            int personId,
            String name,
            Long badge,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            boolean dismissed,
            String companyName,
            String departmentName,
            String jobTitleName) {}

    /** name and badge of a person */
    public record PersonName(String name, Long badge) {}

    /* ---------------- key per company ---------------- */

    /** the companies (not deleted) the caller reaches, with their key; null scope = every company */
    public List<Nr1CompanyDTO> companies(Collection<Integer> scope) {
        var e = HS_TB_01050;
        var c = NR1_EMPRESAS_API;
        Condition inScope = scope == null ? noCondition() : e.PK_ID_TB_01050.in(scope);
        return tenant.dsl()
                .select(
                        e.PK_ID_TB_01050,
                        e.DS_RZ_TB_01050,
                        coalesce(c.CK_ATIVO, inline(false)),
                        c.DS_BASE_LEGAL,
                        c.DT_ALTERADO,
                        c.DS_ALTERADO_POR)
                .from(e)
                .leftJoin(c)
                .on(c.FK_EMPRESA.eq(e.PK_ID_TB_01050))
                .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                .and(inScope)
                .orderBy(e.CD_COD_TB_01050)
                .fetch(r -> new Nr1CompanyDTO(
                        r.value1(), r.value2(), r.value3(), r.value4(), offset(r.value5()), r.value6()));
    }

    public boolean companyExists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01050, HS_TB_01050.PK_ID_TB_01050.eq(id));
    }

    public void saveCompany(int id, boolean active, String legalBasis, String login) {
        saveCompany(tenant.dsl(), id, active, legalBasis, login);
    }

    /** switches a company on/off; an empty legal basis keeps the one already written */
    static void saveCompany(DSLContext d, int id, boolean active, String legalBasis, String login) {
        var c = NR1_EMPRESAS_API;
        d.insertInto(c)
                .set(c.FK_EMPRESA, id)
                .set(c.CK_ATIVO, active)
                .set(c.DS_BASE_LEGAL, legalBasis)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, login)
                .onConflict(c.FK_EMPRESA)
                .doUpdate()
                .set(c.CK_ATIVO, active)
                .set(c.DS_BASE_LEGAL, coalesce(nullif(val(legalBasis), ""), c.DS_BASE_LEGAL))
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, login)
                .execute();
    }

    public void saveAcknowledgement(Acknowledgement a) {
        saveAcknowledgement(tenant.dsl(), a);
    }

    /** the acknowledgement row and the responsible person on the company key */
    static void saveAcknowledgement(DSLContext d, Acknowledgement a) {
        var t = NR1_ATIVACOES_API;
        d.insertInto(t)
                .set(t.DT_QUANDO, a.when())
                .set(t.DS_BASE, a.tenant())
                .set(t.FK_EMPRESA, a.companyId())
                .set(t.CK_ATIVO, a.active())
                .set(t.DS_LOGIN, a.login())
                .set(t.DS_RESP_NOME, a.name())
                .set(t.DS_RESP_CPF, a.cpf())
                .set(t.DS_BASE_LEGAL, a.legalBasis())
                .set(t.DS_TERMO_VERSAO, a.termVersion())
                .set(t.DS_TERMO, a.term())
                .set(t.DS_HASH, a.hash())
                .set(t.DS_IP, a.ip())
                .execute();
        var c = NR1_EMPRESAS_API;
        d.update(c)
                .set(c.DS_RESP_NOME, a.name())
                .set(c.DS_RESP_CPF, a.cpf())
                .where(c.FK_EMPRESA.eq(a.companyId()))
                .execute();
    }

    /** the person's company has the NR-1 switched on? */
    public boolean activeForPerson(int personId) {
        var p = HS_TB_01170;
        var c = NR1_EMPRESAS_API;
        Boolean active = tenant.dsl()
                .select(coalesce(c.CK_ATIVO, inline(false)))
                .from(p)
                .leftJoin(c)
                .on(c.FK_EMPRESA.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(0, Boolean.class);
        return Boolean.TRUE.equals(active);
    }

    /** every person of a company with the NR-1 switched on */
    public Set<Integer> activePeople() {
        var p = HS_TB_01170;
        var c = NR1_EMPRESAS_API;
        return new HashSet<>(tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .join(c)
                .on(c.FK_EMPRESA.eq(p.FK_EMPR_HS_TB_01170).and(c.CK_ATIVO.isTrue()))
                .fetch(p.PK_ID_HS_TB_01170));
    }

    /* ---------------- readings ---------------- */

    /** stores a reading (the same serial updates the numbers); the row returned by the insert */
    public SavedReading saveReading(NewReading r) {
        var f = FACE_NR1_API;
        JSONB json = JSONB.valueOf(r.json());
        // its own savepoint (nested transaction): a failure here never breaks the punch that called it
        return tenant.dsl().transactionResult(cfg -> DSL.using(cfg)
                .insertInto(f)
                .set(f.DS_SERIE, r.serial())
                .set(f.FK_PESSOA, r.personId())
                .set(f.DT_MARC, r.when() == null ? currentLocalDateTime() : val(r.when()))
                .set(f.CD_SERIE, r.source())
                .set(f.NM_SERENIDADE, toFloat(r.serenity()))
                .set(f.NM_TRISTEZA, toFloat(r.sadness()))
                .set(f.NM_TENSAO, toFloat(r.tension()))
                .set(f.NM_FADIGA, toFloat(r.fatigue()))
                .set(f.NM_ESTRESSE, toFloat(r.stress()))
                .set(f.DS_JSON, json)
                .onConflict(f.DS_SERIE)
                .doUpdate()
                .set(f.NM_SERENIDADE, toFloat(r.serenity()))
                .set(f.NM_TRISTEZA, toFloat(r.sadness()))
                .set(f.NM_TENSAO, toFloat(r.tension()))
                .set(f.NM_FADIGA, toFloat(r.fatigue()))
                .set(f.NM_ESTRESSE, toFloat(r.stress()))
                .set(f.DS_JSON, json)
                .returningResult(f.PK_ID, f.DT_MARC)
                .fetchOne(x -> new SavedReading(x.value1(), x.value2())));
    }

    /** readings of the rolling window of the last hours (optionally of one person) */
    public List<ReadingRow> readingsLastHours(int hours, Integer personId) {
        var f = FACE_NR1_API;
        return readings(f.DT_MARC.gt(localDateTimeSub(currentLocalDateTime(), hours, DatePart.HOUR)), personId);
    }

    /** readings of calendar days from..to (inclusive) */
    public List<ReadingRow> readingsByDay(LocalDate from, LocalDate to, Integer personId) {
        var f = FACE_NR1_API;
        return readings(
                f.DT_MARC
                        .ge(from.atStartOfDay())
                        .and(f.DT_MARC.lt(to.plusDays(1).atStartOfDay())),
                personId);
    }

    private List<ReadingRow> readings(Condition period, Integer personId) {
        var f = FACE_NR1_API;
        return tenant.dsl()
                .select(
                        f.DS_SERIE,
                        f.FK_PESSOA,
                        f.DT_MARC,
                        f.CD_SERIE,
                        f.NM_SERENIDADE,
                        f.NM_TRISTEZA,
                        f.NM_TENSAO,
                        f.NM_FADIGA,
                        f.NM_ESTRESSE,
                        f.DS_JSON)
                .from(f)
                .where(period)
                .and(personId == null ? noCondition() : f.FK_PESSOA.eq(personId))
                .orderBy(f.FK_PESSOA, f.DT_MARC)
                .fetch(r -> new ReadingRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10() == null ? null : r.value10().data()));
    }

    /** people (not deleted) of the company / department / job title filters */
    public Set<Integer> filteredPeople(Integer companyId, Integer departmentId, Integer jobTitleId) {
        var p = HS_TB_01170;
        return new HashSet<>(tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(companyId == null ? noCondition() : p.FK_EMPR_HS_TB_01170.eq(companyId))
                .and(departmentId == null ? noCondition() : p.FK_DPT_HS_TB_01170.eq(departmentId))
                .and(jobTitleId == null ? noCondition() : p.FK_CARG_HS_TB_01170.eq(jobTitleId))
                .fetch(p.PK_ID_HS_TB_01170));
    }

    public List<PersonRow> people(Collection<Integer> personIds) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        var d = HS_TB_01060;
        var c = HS_TB_01160;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        p.FK_DPT_HS_TB_01170,
                        p.FK_CARG_HS_TB_01170,
                        coalesce(p.CK_DESL_01170, inline(false)),
                        e.DS_RZ_TB_01050,
                        d.DS_DES_TB_01060,
                        c.DS_DESC_01160)
                .from(p)
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(d)
                .on(d.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.in(personIds))
                .fetch(r -> new PersonRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        Boolean.TRUE.equals(r.value7()),
                        r.value8(),
                        r.value9(),
                        r.value10()));
    }

    public PersonName person(int personId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne(r -> new PersonName(r.value1(), r.value2()));
    }

    /** a local timestamp of the database in the business zone (null stays null) */
    static OffsetDateTime offset(LocalDateTime t) {
        return t == null ? null : t.atZone(Constants.ZONE).toOffsetDateTime();
    }

    private static Float toFloat(Double v) {
        return v == null ? null : v.floatValue();
    }
}

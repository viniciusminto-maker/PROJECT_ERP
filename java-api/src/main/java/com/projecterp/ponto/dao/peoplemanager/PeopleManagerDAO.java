package com.projecterp.ponto.dao.peoplemanager;

import static com.projecterp.ponto.jooq.entities.master.Tables.FACES_GRANTS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.PESSOAS_GESTOR_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.localDateTimeAdd;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.MasterDsl;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.model.PeopleManagerGrant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.DatePart;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * People manager: the marks in pessoas_gestor_api (tenant, db/base/V4) and the grants in faces_grants_api (master,
 * db/master/V3 — the same table of HR's grant), plus the employees and faces the manager sees. jOOQ only.
 */
@Repository
@RequiredArgsConstructor
public class PeopleManagerDAO {
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TenantDsl tenant;
    private final MasterDsl master;

    /** an employee that exists; company may be null */
    public record EmployeeRow(Integer company) {}

    public record ManagedEmployeeRow(
            Integer id,
            String name,
            Long badge,
            String payrollCode,
            String jobTitle,
            Integer company,
            boolean hasFace,
            boolean hasDescriptor) {}

    /* ---------------------------------------------------------------- employees */
    /** the employee (null = does not exist) */
    public EmployeeRow employee(long pk) {
        return employee(tenant.dsl(), pk);
    }

    private static EmployeeRow employee(DSLContext dsl, long pk) {
        return dsl.select(HS_TB_01170.FK_EMPR_HS_TB_01170)
                .from(HS_TB_01170)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq((int) pk))
                .fetchOne(r -> new EmployeeRow(r.value1()));
    }

    /** active employees of these companies (null = all), by name, with the face flags */
    public List<ManagedEmployeeRow> activeEmployees(Collection<Integer> companies) {
        var p = HS_TB_01170;
        var f = FACES;
        var c = HS_TB_01160;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        c.DS_DESC_01160,
                        p.FK_EMPR_HS_TB_01170,
                        when(f.IMG_BS_64.isNull().or(f.IMG_BS_64.eq("")), inline(false))
                                .otherwise(inline(true)),
                        f.FACE_DESCRIPTOR.isNotNull())
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_HS_TB_01170.eq(p.PK_ID_HS_TB_01170.cast(String.class)))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companies))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new ManagedEmployeeRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        Boolean.TRUE.equals(r.value7()),
                        Boolean.TRUE.equals(r.value8())));
    }

    /** the registration photo as stored (base64, with or without "data:"); null when there is none */
    public String photo(long pk) {
        return tenant.dsl()
                .select(FACES.IMG_BS_64)
                .from(FACES)
                .where(FACES.FK_ID_HS_TB_01170.eq(String.valueOf(pk)))
                .limit(1)
                .fetchOne(FACES.IMG_BS_64);
    }

    /** clears photo and face of the employee; how many rows */
    public int removeFace(long pk) {
        return tenant.dsl()
                .update(FACES)
                .set(FACES.IMG_BS_64, (String) null)
                .set(FACES.FACE_DESCRIPTOR, (String) null)
                .set(FACES.DT_CADASTRO, currentLocalDateTime())
                .where(FACES.FK_ID_HS_TB_01170.eq(String.valueOf(pk)))
                .execute();
    }

    /* ---------------------------------------------------------------- marks (tenant) */
    public boolean isManager(long pk) {
        return tenant.dsl().fetchExists(PESSOAS_GESTOR_API, PESSOAS_GESTOR_API.PK.eq((int) pk));
    }

    public void mark(long pk, String by) {
        tenant.dsl()
                .insertInto(PESSOAS_GESTOR_API)
                .set(PESSOAS_GESTOR_API.PK, (int) pk)
                .set(PESSOAS_GESTOR_API.POR, by)
                .onConflict(PESSOAS_GESTOR_API.PK)
                .doNothing()
                .execute();
    }

    public void unmark(long pk) {
        tenant.dsl()
                .deleteFrom(PESSOAS_GESTOR_API)
                .where(PESSOAS_GESTOR_API.PK.eq((int) pk))
                .execute();
    }

    /** the manager's name when marked and active (neither dismissed nor deleted); null otherwise */
    public String activeManagerName(long pk) {
        var g = PESSOAS_GESTOR_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170)
                .from(g)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(g.PK))
                .where(g.PK.eq((int) pk))
                .and(PersonConditions.activePerson(p))
                .fetchOne(p.DS_NOME_HS_TB_01170);
    }

    /* ---------------------------------------------------------------- grants (master) */
    /** cancels the grants a manager already has on the devices of a tenant */
    public void cancelGrantsOf(long manager, String tenantId) {
        master.dsl()
                .update(FACES_GRANTS_API)
                .set(FACES_GRANTS_API.CK_ATIVO, false)
                .where(FACES_GRANTS_API.FK_GESTOR_PESSOA.eq((int) manager))
                .and(FACES_GRANTS_API.DS_TENANT.eq(tenantId))
                .execute();
    }

    /** an active grant by its hash (null = unknown or cancelled) */
    public PeopleManagerGrant findGrant(String hash) {
        var g = FACES_GRANTS_API;
        var u = USUARIOS_API;
        return master.dsl()
                .select(
                        g.DS_LOGIN,
                        g.DS_TENANT,
                        g.DS_EMPRESAS,
                        g.FK_GESTOR_PESSOA,
                        g.DT_EXPIRA.gt(currentLocalDateTime()),
                        coalesce(u.CK_ATIVO, inline(false)))
                .from(g)
                .leftJoin(u)
                .on(u.DS_LOGIN.eq(g.DS_LOGIN))
                .where(g.DS_HASH.eq(hash))
                .and(g.CK_ATIVO.isTrue())
                .fetchOne(r -> new PeopleManagerGrant(
                        r.value1(),
                        r.value2(),
                        companies(r.value3()),
                        r.value4() == null || r.value4() == 0
                                ? null
                                : r.value4().longValue(),
                        Boolean.TRUE.equals(r.value5()),
                        Boolean.TRUE.equals(r.value6())));
    }

    /**
     * stores the manager's grant, valid for days by the database clock (now() + days, as before); companies null =
     * every company; returns when it expires
     */
    public LocalDateTime saveGrant(
            String hash, String login, String tenantId, List<Integer> companies, long manager, int days) {
        var g = FACES_GRANTS_API;
        return master.dsl()
                .insertInto(g)
                .set(g.DS_HASH, hash)
                .set(g.DS_LOGIN, login)
                .set(g.DS_TENANT, tenantId)
                .set(g.DS_EMPRESAS, companies == null ? null : JSON.writeValueAsString(companies))
                .set(g.DT_EXPIRA, localDateTimeAdd(currentLocalDateTime(), days, DatePart.DAY))
                .set(g.FK_GESTOR_PESSOA, (int) manager)
                .returningResult(g.DT_EXPIRA)
                .fetchOne(g.DT_EXPIRA);
    }

    /** ds_empresas: a JSON list of company ids (HR's grant writes numbers, possibly as 1.0) */
    static List<Integer> companies(String stored) {
        if (stored == null || stored.isBlank()) return null;
        JsonNode n;
        try {
            n = JSON.readTree(stored);
        } catch (RuntimeException e) {
            return null;
        }
        if (!n.isArray()) return null;
        List<Integer> out = new ArrayList<>();
        for (JsonNode x : n) if (x.isNumber()) out.add(x.asInt());
        return out;
    }
}

package com.projecterp.ponto.dao.tenants;

import static com.projecterp.ponto.jooq.entities.master.Tables.BASES_ATIVACOES_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.BASES_CANCELAMENTO_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.TENANTS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.MasterDsl;
import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;

/*
 * Client tenants in the master (tenants_api, bases_cancelamento_api, bases_ativacoes_api) and the monitor numbers of each
 * tenant (read on that tenant's pool, whose search_path is its schema). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class TenantsDAO {

    private final MasterDsl master;

    /** a configured tenant (TenantDatabases: fixed + tenants_api) */
    public record TenantRow(String id, String label, String database, String schema, boolean fixed) {}

    public record CountsRow(int active, int dismissed, int withFace, int companies, LocalDateTime lastPunchAt) {}

    public record CompanyRow(Integer id, Integer code, String name) {}

    public record CancellationRow(
            String tenant,
            String label,
            LocalDate date,
            String reason,
            String by,
            LocalDateTime registeredAt,
            String status,
            String result,
            LocalDateTime processedAt) {}

    /** the state of a cancellation: stored status and what it turned off (JSON: usuarios, aparelhos, tenant) */
    public record CancellationState(String status, String reactivate) {}

    public record ActivationRow(
            Long id,
            String tenant,
            String label,
            LocalDateTime at,
            String by,
            String reason,
            String document,
            String attachmentName) {}

    public record AttachmentRow(String name, String type, byte[] content) {}

    /* ---------------------------------------------------------------- directory */
    public List<TenantRow> list() {
        return TenantDatabases.list().stream()
                .map(t -> new TenantRow(
                        String.valueOf(t.get("id")),
                        String.valueOf(t.get("label")),
                        String.valueOf(t.get("database")),
                        String.valueOf(t.get("schema")),
                        Boolean.TRUE.equals(t.get("fixo"))))
                .toList();
    }

    public TenantRow find(String id) {
        TenantDatabases.Cfg c = TenantDatabases.cfg(id);
        return c == null
                ? null
                : new TenantRow(
                        c.id(),
                        c.label(),
                        c.database(),
                        c.schema(),
                        TenantDatabases.fixedTenants().containsKey(c.id()));
    }

    /** re-reads tenants_api now (a tenant was created, cancelled or activated) */
    public void reload() {
        TenantDatabases.reload();
    }

    /** the database and schema of a tenant even when it is inactive (null = not in tenants_api) */
    public TenantRow location(String id) {
        return master.dsl()
                .select(TENANTS_API.DS_TENANT, TENANTS_API.DS_LABEL, TENANTS_API.DS_DATABASE, TENANTS_API.DS_SCHEMA)
                .from(TENANTS_API)
                .where(TENANTS_API.DS_TENANT.eq(id))
                .fetchOne(r -> new TenantRow(r.value1(), r.value2(), r.value3(), r.value4(), false));
    }

    public void insert(String id, String label, String database, String schema) {
        master.dsl()
                .insertInto(TENANTS_API)
                .set(TENANTS_API.DS_TENANT, id)
                .set(TENANTS_API.DS_LABEL, label)
                .set(TENANTS_API.DS_DATABASE, database)
                .set(TENANTS_API.DS_SCHEMA, schema)
                .execute();
    }

    public void delete(String id) {
        master.dsl().deleteFrom(TENANTS_API).where(TENANTS_API.DS_TENANT.eq(id)).execute();
    }

    /** turns the tenant off; false when it was already off */
    public boolean deactivate(String id) {
        return master.dsl()
                        .update(TENANTS_API)
                        .set(TENANTS_API.CK_ATIVO, false)
                        .where(TENANTS_API.DS_TENANT.eq(id))
                        .and(TENANTS_API.CK_ATIVO.isTrue())
                        .execute()
                > 0;
    }

    public void reactivate(String id) {
        master.dsl()
                .update(TENANTS_API)
                .set(TENANTS_API.CK_ATIVO, true)
                .where(TENANTS_API.DS_TENANT.eq(id))
                .execute();
    }

    /* ---------------------------------------------------------------- monitor (each tenant's own pool) */
    private static DSLContext tenantDsl(String id) {
        return TenantDsl.forTenant(id);
    }

    /** employees (active, dismissed, with face), companies and the last punch of a tenant */
    public CountsRow counts(String id) {
        var p = HS_TB_01170;
        var f = FACES;
        var notDeleted = coalesce(p.CK_EXCL_01170, inline(false)).isFalse();
        var dismissed = coalesce(p.CK_DESL_01170, inline(false)).isTrue();
        var companies = field(selectCount()
                .from(HS_TB_01050)
                .where(coalesce(HS_TB_01050.CK_EXC_TB_01050, inline(false)).isFalse()));
        var lastPunch = field(select(max(HS_TB_01311.DT_MARC_TB_01311)).from(HS_TB_01311));
        return tenantDsl(id)
                .select(
                        count().filterWhere(PersonConditions.activePerson(p)),
                        count().filterWhere(notDeleted.and(dismissed)),
                        count().filterWhere(PersonConditions.activePerson(p).and(f.FACE_DESCRIPTOR.isNotNull())),
                        companies,
                        lastPunch)
                .from(p)
                .leftJoin(f)
                .on(f.FK_ID_HS_TB_01170.eq(p.PK_ID_HS_TB_01170.cast(String.class)))
                .fetchOne(r -> new CountsRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** the companies (not deleted) of a tenant, by code */
    public List<CompanyRow> companies(String id) {
        var e = HS_TB_01050;
        return tenantDsl(id)
                .select(e.PK_ID_TB_01050, e.CD_COD_TB_01050, e.DS_RZ_TB_01050)
                .from(e)
                .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                .orderBy(e.CD_COD_TB_01050)
                .fetch(r -> new CompanyRow(r.value1(), r.value2(), r.value3()));
    }

    /* ---------------------------------------------------------------- cancellations */
    /** the cancellations still in force (not undone nor activated), newest first */
    public List<CancellationRow> cancellations(Iterable<String> activeStatuses) {
        var c = BASES_CANCELAMENTO_API;
        var t = TENANTS_API;
        return master.dsl()
                .select(
                        c.DS_TENANT,
                        coalesce(t.DS_LABEL, c.DS_TENANT),
                        c.DT_CANCELAMENTO,
                        c.DS_MOTIVO,
                        c.DS_POR,
                        c.DT_REGISTRO,
                        c.DS_SITUACAO,
                        c.DS_RESULTADO,
                        c.DT_PROCESSADO)
                .from(c)
                .leftJoin(t)
                .on(t.DS_TENANT.eq(c.DS_TENANT))
                .where(c.DS_SITUACAO.notIn(list(activeStatuses)))
                .orderBy(c.DT_REGISTRO.desc())
                .fetch(r -> new CancellationRow(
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

    public CancellationState cancellation(String id) {
        var c = BASES_CANCELAMENTO_API;
        return master.dsl()
                .select(c.DS_SITUACAO, c.DS_REATIVAR)
                .from(c)
                .where(c.DS_TENANT.eq(id))
                .fetchOne(r -> new CancellationState(
                        r.value1(), r.value2() == null ? null : r.value2().data()));
    }

    /** records (or replaces) the cancellation of a tenant */
    public void saveCancellation(
            String id,
            LocalDate date,
            String reason,
            String by,
            String reactivate,
            String status,
            LocalDateTime processedAt) {
        var c = BASES_CANCELAMENTO_API;
        JSONB json = JSONB.valueOf(reactivate);
        master.dsl()
                .insertInto(c)
                .set(c.DS_TENANT, id)
                .set(c.DT_CANCELAMENTO, date)
                .set(c.DS_MOTIVO, reason)
                .set(c.DS_POR, by)
                .set(c.DT_REGISTRO, currentLocalDateTime())
                .set(c.DS_SITUACAO, status)
                .set(c.DS_RESULTADO, (String) null)
                .set(c.DT_PROCESSADO, processedAt)
                .set(c.DS_REATIVAR, json)
                .onConflict(c.DS_TENANT)
                .doUpdate()
                .set(c.DT_CANCELAMENTO, date)
                .set(c.DS_MOTIVO, reason)
                .set(c.DS_POR, by)
                .set(c.DT_REGISTRO, currentLocalDateTime())
                .set(c.DS_SITUACAO, status)
                .set(c.DS_RESULTADO, (String) null)
                .set(c.DT_PROCESSADO, processedAt)
                .set(c.DS_REATIVAR, json)
                .execute();
    }

    /** the cancellation ends: status and the result text of the screen */
    public void markActivated(String id, String status, String result) {
        var c = BASES_CANCELAMENTO_API;
        master.dsl()
                .update(c)
                .set(c.DS_SITUACAO, status)
                .set(c.DS_RESULTADO, result)
                .where(c.DS_TENANT.eq(id))
                .execute();
    }

    /* ---------------------------------------------------------------- activations (insert only) */
    public void saveActivation(
            String id,
            String login,
            String ip,
            String statusBefore,
            String reason,
            String document,
            String attachmentName,
            String attachmentType,
            byte[] attachment) {
        var a = BASES_ATIVACOES_API;
        master.dsl()
                .insertInto(a)
                .set(a.DS_TENANT, id)
                .set(a.DS_LOGIN, login)
                .set(a.DS_IP, ip)
                .set(a.DS_SITUACAO_ANTES, statusBefore)
                .set(a.DS_MOTIVO, reason)
                .set(a.DS_DOCUMENTO, document)
                .set(a.DS_ANEXO_NOME, attachmentName)
                .set(a.DS_ANEXO_TIPO, attachmentType)
                .set(a.BT_ANEXO, attachment)
                .execute();
    }

    /** the last 200 activations, newest first */
    public List<ActivationRow> activations(int limit) {
        var a = BASES_ATIVACOES_API;
        var t = TENANTS_API;
        return master.dsl()
                .select(
                        a.PK_ID,
                        a.DS_TENANT,
                        coalesce(t.DS_LABEL, a.DS_TENANT),
                        a.DT_QUANDO,
                        a.DS_LOGIN,
                        a.DS_MOTIVO,
                        a.DS_DOCUMENTO,
                        a.DS_ANEXO_NOME)
                .from(a)
                .leftJoin(t)
                .on(t.DS_TENANT.eq(a.DS_TENANT))
                .orderBy(a.PK_ID.desc())
                .limit(limit)
                .fetch(r -> new ActivationRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    public AttachmentRow attachment(long id) {
        var a = BASES_ATIVACOES_API;
        return master.dsl()
                .select(a.DS_ANEXO_NOME, a.DS_ANEXO_TIPO, a.BT_ANEXO)
                .from(a)
                .where(a.PK_ID.eq(id))
                .fetchOne(r -> new AttachmentRow(r.value1(), r.value2(), r.value3()));
    }

    private static List<String> list(Iterable<String> values) {
        List<String> out = new java.util.ArrayList<>();
        values.forEach(out::add);
        return out;
    }
}

package com.projecterp.ponto.dao.nr1;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACE_NR1_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01981;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.NR1_EMPRESAS_API;
import static org.jooq.impl.DSL.cast;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDate;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.not;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.db.TenantDatabases;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.nr1.Nr1KeyCompanyDTO;
import com.projecterp.ponto.utils.CpfUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Settings -> NR-1 (master only): the NR-1 key of EVERY tenant on one screen. This is the one place that reaches a
 * tenant other than the session's, on purpose: the tenant comes from the configured tenant list (TenantDatabases),
 * never from free text, and the service only calls it for the master. Same statements as Nr1DAO (its static methods),
 * on that tenant's pool and schema; a change runs in one transaction of that tenant.
 */
@Repository
public class Nr1KeysDAO {
    /** hs_tb_01981.fk_idu_tb_01030: the Saturno user that owns the log row (no API users there, see ADR-004) */
    private static final String SATURNO_USER = "1";

    /** the table name written in the operations log for a key change */
    private static final String LOG_TABLE = "NR1_EMPRESAS_API";

    /** a configured tenant: id, label, database and schema */
    public record TenantRow(String id, String label, String database, String schema) {}

    /** every configured tenant, in the configured order */
    public List<TenantRow> tenants() {
        List<TenantRow> out = new ArrayList<>();
        for (Map<String, Object> t : TenantDatabases.list())
            out.add(new TenantRow(
                    String.valueOf(t.get("id")),
                    String.valueOf(t.get("label")),
                    String.valueOf(t.get("database")),
                    String.valueOf(t.get("schema"))));
        return out;
    }

    /** "database|schema" of a tenant (tenants sharing the same schema count together); the id when unknown */
    public String tenantKey(String tenantId) {
        TenantDatabases.Cfg c = TenantDatabases.cfg(tenantId);
        return c == null ? String.valueOf(tenantId) : c.database() + "|" + c.schema();
    }

    public boolean tenantExists(String tenantId) {
        return TenantDatabases.cfg(tenantId) != null;
    }

    /** the companies (not deleted) of a tenant with their key and the counters of the screen */
    public List<Nr1KeyCompanyDTO> companiesWithCounts(String tenantId) {
        var e = HS_TB_01050;
        var c = NR1_EMPRESAS_API;
        var p = HS_TB_01170;
        var f = FACE_NR1_API;
        var x = FACES;
        var m = HS_TB_01310;
        var notDismissed = not(coalesce(p.CK_DESL_01170, inline(false)));
        var employees = field(selectCount()
                .from(p)
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050))
                .and(notDismissed));
        var faces = field(selectCount()
                .from(x)
                .join(p)
                .on(x.FK_ID_HS_TB_01170.eq(cast(p.PK_ID_HS_TB_01170, SQLDataType.VARCHAR)))
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050))
                .and(notDismissed));
        var readings = field(selectCount()
                .from(f)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(f.FK_PESSOA))
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050)));
        var last = field(select(max(f.DT_MARC))
                .from(f)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(f.FK_PESSOA))
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050)));
        var punchesToday = field(selectCount()
                .from(m)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(m.FK_FUNC_01170))
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050))
                .and(m.DT_CRIACAO.ge(currentLocalDate().cast(SQLDataType.LOCALDATETIME)))
                .and(not(coalesce(m.CK_EXCL_01310, inline(false)))));
        return dsl(tenantId)
                .select(
                        e.PK_ID_TB_01050,
                        e.CD_COD_TB_01050,
                        e.DS_RZ_TB_01050,
                        coalesce(c.CK_ATIVO, inline(false)),
                        c.DS_BASE_LEGAL,
                        c.DT_ALTERADO,
                        c.DS_ALTERADO_POR,
                        c.DS_RESP_NOME,
                        c.DS_RESP_CPF,
                        employees,
                        faces,
                        readings,
                        last,
                        punchesToday)
                .from(e)
                .leftJoin(c)
                .on(c.FK_EMPRESA.eq(e.PK_ID_TB_01050))
                .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                .orderBy(e.CD_COD_TB_01050, e.PK_ID_TB_01050)
                .fetch(r -> new Nr1KeyCompanyDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        Nr1DAO.offset(r.value6()),
                        r.value7(),
                        r.value8(),
                        maskedCpf(r.value9()),
                        r.value10(),
                        r.value11(),
                        r.value12(),
                        Nr1DAO.offset(r.value13()),
                        r.value14()));
    }

    /** the active companies of a tenant: all of them (companyId null) or that one, when it exists */
    public List<Integer> activeCompanyIds(String tenantId, Integer companyId) {
        var e = HS_TB_01050;
        return dsl(tenantId)
                .select(e.PK_ID_TB_01050)
                .from(e)
                .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                .and(companyId == null ? DSL.noCondition() : e.PK_ID_TB_01050.eq(companyId))
                .fetch(e.PK_ID_TB_01050);
    }

    /**
     * switches the companies, writes their acknowledgements and the operations log rows (real login and IP), in one
     * transaction of that tenant: no change without its record
     */
    public void saveCompanies(
            String tenantId,
            List<Integer> companyIds,
            boolean active,
            String legalBasis,
            String login,
            String ip,
            IntFunction<Nr1DAO.Acknowledgement> acknowledgement,
            IntFunction<String> logText) {
        dsl(tenantId).transaction(cfg -> {
            DSLContext d = DSL.using(cfg);
            for (int id : companyIds) {
                Nr1DAO.saveCompany(d, id, active, legalBasis, login);
                Nr1DAO.saveAcknowledgement(d, acknowledgement.apply(id));
                var l = HS_TB_01981;
                d.insertInto(l)
                        .set(l.FK_IDU_TB_01030, SATURNO_USER)
                        .set(l.DS_TIP_TB_01981, "U")
                        .set(l.DS_TAB_TB_01981, LOG_TABLE)
                        .set(l.DS_OBS_TB_01981, logText.apply(id))
                        .set(l.DT_DATA_TB_01981, currentLocalDateTime())
                        .set(l.DS_LOGIN_API, login)
                        .set(l.DS_IP_API, ip)
                        .execute();
            }
        });
    }

    /** "***.456.789-**" for a stored 11-digit CPF, else null */
    static String maskedCpf(String cpf) {
        return cpf != null && cpf.length() == 11 ? CpfUtils.mask(cpf) : null;
    }

    /** jOOQ on a configured tenant: its pool, its schema in place of the generated "tenant" schema */
    private DSLContext dsl(String tenantId) {
        return TenantDsl.forTenant(tenantId);
    }
}

package com.projecterp.ponto.dao.persons;

import static com.projecterp.ponto.jooq.entities.master.Tables.FACES_GRANTS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_EMPRESAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.localDateTimeAdd;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.springframework.stereotype.Repository;

/*
 * Offline access of the devices, in the master: the grant for registering faces offline (faces_grants_api) and the
 * logins a device may accept without internet (usuarios_api / usuarios_empresas_api). jOOQ only (MasterDsl); the
 * transaction is the service's (masterTransactionManager).
 */
@Repository
@RequiredArgsConstructor
public class OfflineAccessDAO {
    private final MasterDsl master;

    /** stores the grant hash for days; returns when it expires */
    public LocalDateTime insertGrant(String hash, String login, String tenant, String companiesJson, int days) {
        var g = FACES_GRANTS_API;
        return master.dsl()
                .insertInto(g)
                .set(g.DS_HASH, hash)
                .set(g.DS_LOGIN, login)
                .set(g.DS_TENANT, tenant)
                .set(g.DS_EMPRESAS, companiesJson)
                .set(g.DT_EXPIRA, localDateTimeAdd(org.jooq.impl.DSL.currentLocalDateTime(), days, DatePart.DAY))
                .returningResult(g.DT_EXPIRA)
                .fetchOne(g.DT_EXPIRA);
    }

    /**
     * the active users of the tenant that are not master; a device restricted to companies only gets the users with
     * every company (no row in usuarios_empresas_api) or with one of the device's companies
     */
    public List<String> deviceLogins(String tenant, Collection<Integer> companyIds) {
        var u = USUARIOS_API;
        var e = USUARIOS_EMPRESAS_API;
        Condition companies = noCondition();
        if (companyIds != null) {
            Condition ofUser = e.FK_ID_USUARIO.eq(u.PK_ID_USUARIO).and(e.DS_TENANT.eq(u.DS_TENANT));
            companies = notExists(selectOne().from(e).where(ofUser))
                    .or(exists(selectOne().from(e).where(ofUser).and(e.FK_EMPRESA.in(companyIds))));
        }
        return master.dsl()
                .select(u.DS_LOGIN)
                .from(u)
                .where(u.CK_ATIVO.isTrue())
                .and(u.DS_TENANT.eq(tenant))
                .and(coalesce(u.CK_MASTER, inline(false)).isFalse())
                .and(companies)
                .fetch(u.DS_LOGIN);
    }
}

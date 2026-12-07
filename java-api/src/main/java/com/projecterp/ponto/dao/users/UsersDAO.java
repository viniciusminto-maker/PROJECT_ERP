package com.projecterp.ponto.dao.users;

import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_EMPRESAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * Panel users in the master (usuarios_api) and the companies each one may reach (usuarios_empresas_api): login, MFA,
 * password changes and the user management screen. jOOQ only (MasterDsl); the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class UsersDAO {
    /** a temporary password is stored as changed at this date: it is already expired, the user changes it at login */
    public static final LocalDateTime TEMPORARY_PASSWORD_DATE = LocalDateTime.of(1970, 1, 1, 0, 0);

    private final MasterDsl master;

    public record UserRow(
            Integer id,
            String login,
            String tenant,
            boolean active,
            boolean master,
            boolean manageUsers,
            String passwordHash,
            boolean mfa,
            String mfaSecret,
            String mfaPending,
            Long mfaStep,
            LocalDateTime passwordChangedAt,
            LocalDateTime createdAt,
            LocalDateTime lastLoginAt) {}

    public record UserCompanyRow(Integer userId, String tenant, Integer companyId) {}

    private static final SelectField<?>[] USER_FIELDS = {
        USUARIOS_API.PK_ID_USUARIO,
        USUARIOS_API.DS_LOGIN,
        USUARIOS_API.DS_TENANT,
        USUARIOS_API.CK_ATIVO,
        coalesce(USUARIOS_API.CK_MASTER, inline(false)).as("master"),
        coalesce(USUARIOS_API.CK_GERIR_USUARIOS, inline(false)).as("manage"),
        USUARIOS_API.DS_SENHA,
        coalesce(USUARIOS_API.CK_MFA, inline(false)).as("mfa"),
        USUARIOS_API.DS_MFA_SEGREDO,
        USUARIOS_API.DS_MFA_PENDENTE,
        USUARIOS_API.NR_MFA_PASSO,
        USUARIOS_API.DT_SENHA,
        USUARIOS_API.DT_CRIACAO,
        USUARIOS_API.DT_ULTIMO_LOGIN
    };

    private static UserRow toUser(Record r) {
        return new UserRow(
                r.get(USUARIOS_API.PK_ID_USUARIO),
                r.get(USUARIOS_API.DS_LOGIN),
                r.get(USUARIOS_API.DS_TENANT),
                Boolean.TRUE.equals(r.get(USUARIOS_API.CK_ATIVO)),
                Boolean.TRUE.equals(r.get("master", Boolean.class)),
                Boolean.TRUE.equals(r.get("manage", Boolean.class)),
                r.get(USUARIOS_API.DS_SENHA),
                Boolean.TRUE.equals(r.get("mfa", Boolean.class)),
                r.get(USUARIOS_API.DS_MFA_SEGREDO),
                r.get(USUARIOS_API.DS_MFA_PENDENTE),
                r.get(USUARIOS_API.NR_MFA_PASSO),
                r.get(USUARIOS_API.DT_SENHA),
                r.get(USUARIOS_API.DT_CRIACAO),
                r.get(USUARIOS_API.DT_ULTIMO_LOGIN));
    }

    private UserRow one(Condition where) {
        return master.dsl()
                .select(USER_FIELDS)
                .from(USUARIOS_API)
                .where(where)
                .limit(1)
                .fetchOne(UsersDAO::toUser);
    }

    /* ---------------------------------------------------------------- reads */
    public UserRow activeByLogin(String login) {
        return one(USUARIOS_API.DS_LOGIN.eq(login).and(USUARIOS_API.CK_ATIVO.isTrue()));
    }

    public UserRow activeById(int id) {
        return one(USUARIOS_API.PK_ID_USUARIO.eq(id).and(USUARIOS_API.CK_ATIVO.isTrue()));
    }

    /** a login is unique among active and inactive users */
    public boolean existsByLogin(String login) {
        return master.dsl().fetchExists(USUARIOS_API, USUARIOS_API.DS_LOGIN.eq(login));
    }

    /** active or not */
    public UserRow byId(int id) {
        return one(USUARIOS_API.PK_ID_USUARIO.eq(id));
    }

    /** every user (tenant null) or the non-master users of one tenant, by login */
    public List<UserRow> list(String tenant) {
        Condition where = tenant == null
                ? DSL.noCondition()
                : USUARIOS_API
                        .DS_TENANT
                        .eq(tenant)
                        .and(coalesce(USUARIOS_API.CK_MASTER, inline(false)).isFalse());
        return master.dsl()
                .select(USER_FIELDS)
                .from(USUARIOS_API)
                .where(where)
                .orderBy(USUARIOS_API.DS_LOGIN)
                .fetch(UsersDAO::toUser);
    }

    public List<UserCompanyRow> companiesOf(Collection<Integer> userIds) {
        var e = USUARIOS_EMPRESAS_API;
        return master.dsl()
                .select(e.FK_ID_USUARIO, e.DS_TENANT, e.FK_EMPRESA)
                .from(e)
                .where(e.FK_ID_USUARIO.in(userIds))
                .fetch(r -> new UserCompanyRow(r.value1(), r.value2(), r.value3()));
    }

    /** companies the user may reach in a tenant (empty = every company) */
    public List<Integer> companiesIn(int userId, String tenant) {
        var e = USUARIOS_EMPRESAS_API;
        return master.dsl()
                .select(e.FK_EMPRESA)
                .from(e)
                .where(e.FK_ID_USUARIO.eq(userId))
                .and(e.DS_TENANT.eq(tenant))
                .fetch(e.FK_EMPRESA);
    }

    /** active users per tenant (monitor) */
    public Map<String, Integer> activeCountByTenant() {
        return master.dsl()
                .select(USUARIOS_API.DS_TENANT, count().filterWhere(USUARIOS_API.CK_ATIVO.isTrue()))
                .from(USUARIOS_API)
                .groupBy(USUARIOS_API.DS_TENANT)
                .fetchMap(r -> r.value1(), r -> r.value2());
    }

    /* ---------------------------------------------------------------- second factor */
    /** stores the step used only when it is newer; false = this code was already used */
    public boolean useMfaStep(int id, long step) {
        return master.dsl()
                        .update(USUARIOS_API)
                        .set(USUARIOS_API.NR_MFA_PASSO, step)
                        .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                        .and(coalesce(USUARIOS_API.NR_MFA_PASSO, inline(-1L)).lt(step))
                        .execute()
                > 0;
    }

    public void setPendingMfa(int id, String encryptedSecret) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.DS_MFA_PENDENTE, encryptedSecret)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    public void activateMfa(int id, long step) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_MFA, true)
                .set(USUARIOS_API.DS_MFA_SEGREDO, USUARIOS_API.DS_MFA_PENDENTE)
                .set(USUARIOS_API.DS_MFA_PENDENTE, (String) null)
                .set(USUARIOS_API.NR_MFA_PASSO, step)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    /** turns the authenticator off; the login of the user, or null when the user does not exist */
    public String disableMfa(int id) {
        return master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_MFA, false)
                .set(USUARIOS_API.DS_MFA_SEGREDO, (String) null)
                .set(USUARIOS_API.DS_MFA_PENDENTE, (String) null)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .returningResult(USUARIOS_API.DS_LOGIN)
                .fetchOne(USUARIOS_API.DS_LOGIN);
    }

    /* ---------------------------------------------------------------- passwords */
    /** old hash format rewritten after a right login (only if the hash is still the checked one) */
    public void rehashPassword(int id, String hash, String offline, String expectedHash) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.DS_SENHA, hash)
                .set(USUARIOS_API.DS_SENHA_OFF, offline)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .and(USUARIOS_API.DS_SENHA.eq(expectedHash))
                .execute();
    }

    /** the user's own change, only if the password is still the checked one (false = changed elsewhere) */
    public boolean changeOwnPassword(int id, String hash, String offline, String expectedHash) {
        return master.dsl()
                        .update(USUARIOS_API)
                        .set(USUARIOS_API.DS_SENHA, hash)
                        .set(USUARIOS_API.DS_SENHA_OFF, offline)
                        .set(USUARIOS_API.DT_SENHA, currentLocalDateTime())
                        .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                        .and(USUARIOS_API.DS_SENHA.eq(expectedHash))
                        .execute()
                > 0;
    }

    /** a password set by someone else is temporary: already expired */
    public void setTemporaryPassword(int id, String hash, String offline) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.DS_SENHA, hash)
                .set(USUARIOS_API.DS_SENHA_OFF, offline)
                .set(USUARIOS_API.DT_SENHA, TEMPORARY_PASSWORD_DATE)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    public void touchLastLogin(int id) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.DT_ULTIMO_LOGIN, currentLocalDateTime())
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    /* ---------------------------------------------------------------- management */
    /** a new user with a temporary password; the new id */
    public int insert(String login, String hash, String offline, String tenant, boolean isMaster, boolean manage) {
        return master.dsl()
                .insertInto(USUARIOS_API)
                .set(USUARIOS_API.DS_LOGIN, login)
                .set(USUARIOS_API.DS_SENHA, hash)
                .set(USUARIOS_API.DS_SENHA_OFF, offline)
                .set(USUARIOS_API.DS_TENANT, tenant)
                .set(USUARIOS_API.CK_MASTER, isMaster)
                .set(USUARIOS_API.CK_GERIR_USUARIOS, manage)
                .set(USUARIOS_API.DT_SENHA, TEMPORARY_PASSWORD_DATE)
                .returningResult(USUARIOS_API.PK_ID_USUARIO)
                .fetchOne(USUARIOS_API.PK_ID_USUARIO);
    }

    public void updateTenantAndMaster(int id, String tenant, boolean isMaster) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.DS_TENANT, tenant)
                .set(USUARIOS_API.CK_MASTER, isMaster)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    public void updateManageUsers(int id, boolean manage) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_GERIR_USUARIOS, manage)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
    }

    /** replaces the companies of the user (any tenant) with these of one tenant */
    public void replaceCompanies(int id, String tenant, Collection<Integer> companyIds) {
        var e = USUARIOS_EMPRESAS_API;
        master.dsl().deleteFrom(e).where(e.FK_ID_USUARIO.eq(id)).execute();
        for (Integer companyId : companyIds)
            master.dsl()
                    .insertInto(e)
                    .set(e.FK_ID_USUARIO, id)
                    .set(e.DS_TENANT, tenant)
                    .set(e.FK_EMPRESA, companyId)
                    .execute();
    }

    /** activates or deactivates; the user after the change (null when it does not exist) */
    public UserRow setActive(int id, boolean active) {
        int n = master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_ATIVO, active)
                .where(USUARIOS_API.PK_ID_USUARIO.eq(id))
                .execute();
        return n == 0 ? null : byId(id);
    }

    /** cancellation: deactivates the active non-master users of a tenant; their logins */
    public List<String> deactivateTenantUsers(String tenant) {
        return master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_ATIVO, false)
                .where(USUARIOS_API.DS_TENANT.eq(tenant))
                .and(USUARIOS_API.CK_ATIVO.isTrue())
                .and(coalesce(USUARIOS_API.CK_MASTER, inline(false)).isFalse())
                .returningResult(USUARIOS_API.DS_LOGIN)
                .fetch(USUARIOS_API.DS_LOGIN);
    }

    /** activation: the users the cancellation turned off come back */
    public void reactivateTenantUsers(String tenant, Collection<String> logins) {
        master.dsl()
                .update(USUARIOS_API)
                .set(USUARIOS_API.CK_ATIVO, true)
                .where(USUARIOS_API.DS_TENANT.eq(tenant))
                .and(USUARIOS_API.DS_LOGIN.in(logins))
                .execute();
    }
}

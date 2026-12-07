package com.projecterp.ponto.dao.auth;

import static com.projecterp.ponto.jooq.entities.master.Tables.ALMOX_CRED_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.DISPOSITIVOS_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.SESSOES_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.USUARIOS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.currentOffsetDateTime;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * Sessions, paired devices and the warehouse credential in the master (sessoes_api, usuarios_api, usuarios_empresas_api,
 * dispositivos_api, almox_cred_api). Only token hashes are stored. jOOQ only (MasterDsl); every call is one statement.
 */
@Repository
@RequiredArgsConstructor
public class SessionsDAO {
    private final MasterDsl master;

    /** an active-or-not session joined with its (active) user; user fields are null when the user is gone */
    public record SessionRow(
            Long sessionId,
            String login,
            String tenant,
            LocalDateTime expiresAt,
            boolean active,
            Integer userId,
            boolean master,
            boolean mfa,
            boolean manageUsers,
            LocalDateTime passwordChangedAt) {}

    public record RefreshRow(
            Long sessionId, String login, String tenant, LocalDateTime refreshExpiresAt, boolean active) {}

    public record DeviceRow(Integer id, String name, String tenant, boolean active, List<Integer> companyIds) {}

    public record WarehouseRow(String login, Integer userId, boolean master) {}

    public void insertSession(
            String tokenHash,
            String refreshHash,
            String login,
            String tenant,
            LocalDateTime expires,
            LocalDateTime refreshExpires) {
        master.dsl()
                .insertInto(SESSOES_API)
                .set(SESSOES_API.DS_TOKEN, tokenHash)
                .set(SESSOES_API.DS_REFRESH, refreshHash)
                .set(SESSOES_API.DS_LOGIN, login)
                .set(SESSOES_API.DS_TENANT, tenant)
                .set(SESSOES_API.DT_EXPIRA, expires)
                .set(SESSOES_API.DT_REFRESH_EXP, refreshExpires)
                .execute();
    }

    public SessionRow sessionByToken(String tokenHash) {
        var s = SESSOES_API;
        var u = USUARIOS_API;
        return master.dsl()
                .select(
                        s.PK_ID_SESSAO,
                        s.DS_LOGIN,
                        s.DS_TENANT,
                        s.DT_EXPIRA,
                        s.CK_ATIVO,
                        u.PK_ID_USUARIO,
                        coalesce(u.CK_MASTER, inline(false)),
                        coalesce(u.CK_MFA, inline(false)),
                        coalesce(u.CK_GERIR_USUARIOS, inline(false)),
                        u.DT_SENHA)
                .from(s)
                .leftJoin(u)
                .on(u.DS_LOGIN.eq(s.DS_LOGIN))
                .and(u.CK_ATIVO.isTrue())
                .where(s.DS_TOKEN.eq(tokenHash))
                .fetchOne(r -> new SessionRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Boolean.TRUE.equals(r.value5()),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10()));
    }

    public void touchSession(long sessionId) {
        master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.DT_ULTIMO_USO, currentLocalDateTime())
                .where(SESSOES_API.PK_ID_SESSAO.eq(sessionId))
                .execute();
    }

    public void revokeByToken(String tokenHash) {
        master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.CK_ATIVO, false)
                .where(SESSOES_API.DS_TOKEN.eq(tokenHash))
                .execute();
    }

    public RefreshRow sessionByRefresh(String refreshHash) {
        var s = SESSOES_API;
        return master.dsl()
                .select(s.PK_ID_SESSAO, s.DS_LOGIN, s.DS_TENANT, s.DT_REFRESH_EXP, s.CK_ATIVO)
                .from(s)
                .where(s.DS_REFRESH.eq(refreshHash))
                .fetchOne(r -> new RefreshRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5())));
    }

    public void revokeById(long sessionId) {
        master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.CK_ATIVO, false)
                .where(SESSOES_API.PK_ID_SESSAO.eq(sessionId))
                .execute();
    }

    /** ends every active session of a login; how many were ended */
    public int revokeAllOf(String login) {
        return master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.CK_ATIVO, false)
                .where(SESSOES_API.DS_LOGIN.eq(login))
                .and(SESSOES_API.CK_ATIVO.isTrue())
                .execute();
    }

    /** ends the other sessions of a login (keeps the one of this token) */
    public void revokeOthersOf(String login, String keepTokenHash) {
        master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.CK_ATIVO, false)
                .where(SESSOES_API.DS_LOGIN.eq(login))
                .and(SESSOES_API.DS_TOKEN.ne(keepTokenHash))
                .execute();
    }

    /** ends every session of a tenant (cancellation) */
    public void revokeAllOfTenant(String tenant) {
        master.dsl()
                .update(SESSOES_API)
                .set(SESSOES_API.CK_ATIVO, false)
                .where(SESSOES_API.DS_TENANT.eq(tenant))
                .execute();
    }

    public DeviceRow deviceByToken(String tokenHash) {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .select(d.PK_ID_DISPOSITIVO, d.DS_NOME, d.DS_TENANT, d.CK_ATIVO, d.DS_EMPRESAS)
                .from(d)
                .where(d.DS_TOKEN.eq(tokenHash))
                .fetchOne(r -> new DeviceRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        Boolean.TRUE.equals(r.value4()),
                        r.value5() == null ? List.of() : Arrays.asList(r.value5())));
    }

    /** a valid (active, not expired) warehouse credential of this device and tenant, with its active user */
    public WarehouseRow warehouseCredential(String credentialHash, String tenant, long deviceId) {
        var c = ALMOX_CRED_API;
        var u = USUARIOS_API;
        return master.dsl()
                .select(c.DS_LOGIN, u.PK_ID_USUARIO, coalesce(u.CK_MASTER, inline(false)))
                .from(c)
                .join(u)
                .on(u.DS_LOGIN.eq(c.DS_LOGIN))
                .and(u.CK_ATIVO.isTrue())
                .where(c.DS_HASH.eq(credentialHash))
                .and(c.CK_ATIVO.isTrue())
                .and(c.DT_EXPIRA.gt(currentOffsetDateTime()))
                .and(c.DS_TENANT.eq(tenant))
                .and(c.FK_DISPOSITIVO.eq((int) deviceId))
                .fetchOne(r -> new WarehouseRow(r.value1(), r.value2(), r.value3()));
    }

    public void touchDevice(long deviceId) {
        master.dsl()
                .update(DISPOSITIVOS_API)
                .set(DISPOSITIVOS_API.DT_ULTIMO_USO, currentLocalDateTime())
                .where(DISPOSITIVOS_API.PK_ID_DISPOSITIVO.eq((int) deviceId))
                .execute();
    }

    /** a trivial statement on the master (health check) */
    public void ping() {
        master.dsl().selectOne().fetch();
    }

    /** expired sessions, and inactive ones unused for 7 days, leave the master; how many */
    public int deleteExpired() {
        var now = org.jooq.impl.DSL.currentLocalDateTime();
        return master.dsl()
                .deleteFrom(SESSOES_API)
                .where(SESSOES_API.DT_REFRESH_EXP.lt(now))
                .or(SESSOES_API
                        .CK_ATIVO
                        .isFalse()
                        .and(org.jooq
                                .impl
                                .DSL
                                .coalesce(SESSOES_API.DT_ULTIMO_USO, SESSOES_API.DT_CRIACAO)
                                .lt(org.jooq.impl.DSL.localDateTimeSub(
                                        now, INACTIVE_SESSION_DAYS, org.jooq.DatePart.DAY))))
                .execute();
    }

    /** inactive sessions are kept this many days after the last use */
    static final int INACTIVE_SESSION_DAYS = 7;
}

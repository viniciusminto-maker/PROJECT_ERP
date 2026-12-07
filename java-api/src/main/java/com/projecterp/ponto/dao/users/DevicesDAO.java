package com.projecterp.ponto.dao.users;

import static com.projecterp.ponto.jooq.entities.master.Tables.ALMOX_CRED_API;
import static com.projecterp.ponto.jooq.entities.master.Tables.DISPOSITIVOS_API;
import static org.jooq.impl.DSL.count;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

/*
 * Paired devices of the app (dispositivos_api) and the warehouse credential of the offline app (almox_cred_api), in the
 * master. Only the token hash is checked; the encrypted token is kept to show the QR again. jOOQ only (MasterDsl).
 */
@Repository
@RequiredArgsConstructor
public class DevicesDAO {
    private final MasterDsl master;

    public record DeviceRow(
            Integer id,
            String name,
            String tenant,
            String location,
            boolean active,
            LocalDateTime createdAt,
            LocalDateTime lastUsedAt,
            List<Integer> companyIds,
            String encryptedToken) {}

    private static DeviceRow toDevice(Record r) {
        var d = DISPOSITIVOS_API;
        Integer[] companies = r.get(d.DS_EMPRESAS);
        return new DeviceRow(
                r.get(d.PK_ID_DISPOSITIVO),
                r.get(d.DS_NOME),
                r.get(d.DS_TENANT),
                r.get(d.DS_LOCAL),
                Boolean.TRUE.equals(r.get(d.CK_ATIVO)),
                r.get(d.DT_CRIACAO),
                r.get(d.DT_ULTIMO_USO),
                companies == null ? List.of() : Arrays.asList(companies),
                r.get(d.DS_TOKEN_CIFRADO));
    }

    public DeviceRow byId(int id) {
        return master.dsl()
                .selectFrom(DISPOSITIVOS_API)
                .where(DISPOSITIVOS_API.PK_ID_DISPOSITIVO.eq(id))
                .fetchOne(DevicesDAO::toDevice);
    }

    /** every device (tenant null) or the devices of one tenant, newest first */
    public List<DeviceRow> list(String tenant) {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .selectFrom(d)
                .where(tenant == null ? org.jooq.impl.DSL.noCondition() : d.DS_TENANT.eq(tenant))
                .orderBy(d.DT_CRIACAO.desc())
                .fetch(DevicesDAO::toDevice);
    }

    /** an ACTIVE device by its token hash (warehouse credential) */
    public DeviceRow activeByTokenHash(String tokenHash) {
        return master.dsl()
                .selectFrom(DISPOSITIVOS_API)
                .where(DISPOSITIVOS_API.DS_TOKEN.eq(tokenHash))
                .and(DISPOSITIVOS_API.CK_ATIVO.isTrue())
                .fetchOne(DevicesDAO::toDevice);
    }

    /** a new device; companies null = every company of the tenant. The new id. */
    public int insert(
            String tokenHash,
            String encryptedToken,
            String name,
            String tenant,
            String location,
            List<Integer> companyIds) {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .insertInto(d)
                .set(d.DS_TOKEN, tokenHash)
                .set(d.DS_TOKEN_CIFRADO, encryptedToken)
                .set(d.DS_NOME, name)
                .set(d.DS_TENANT, tenant)
                .set(d.DS_LOCAL, location)
                .set(d.DS_EMPRESAS, companyIds == null ? null : companyIds.toArray(Integer[]::new))
                .returningResult(d.PK_ID_DISPOSITIVO)
                .fetchOne(d.PK_ID_DISPOSITIVO);
    }

    /** activates or deactivates; the device name (null when it does not exist) */
    public String setActive(int id, boolean active) {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .update(d)
                .set(d.CK_ATIVO, active)
                .where(d.PK_ID_DISPOSITIVO.eq(id))
                .returningResult(d.DS_NOME)
                .fetchOne(d.DS_NOME);
    }

    /** active devices per tenant (monitor) */
    public Map<String, Integer> activeCountByTenant() {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .select(d.DS_TENANT, count().filterWhere(d.CK_ATIVO.isTrue()))
                .from(d)
                .groupBy(d.DS_TENANT)
                .fetchMap(r -> r.value1(), r -> r.value2());
    }

    /** cancellation: deactivates the active devices of a tenant; their ids */
    public List<Integer> deactivateTenantDevices(String tenant) {
        var d = DISPOSITIVOS_API;
        return master.dsl()
                .update(d)
                .set(d.CK_ATIVO, false)
                .where(d.DS_TENANT.eq(tenant))
                .and(d.CK_ATIVO.isTrue())
                .returningResult(d.PK_ID_DISPOSITIVO)
                .fetch(d.PK_ID_DISPOSITIVO);
    }

    /** activation: the devices the cancellation turned off come back */
    public void reactivateTenantDevices(String tenant, Collection<Integer> ids) {
        var d = DISPOSITIVOS_API;
        master.dsl()
                .update(d)
                .set(d.CK_ATIVO, true)
                .where(d.DS_TENANT.eq(tenant))
                .and(d.PK_ID_DISPOSITIVO.in(ids))
                .execute();
    }

    /* ---------------------------------------------------------------- warehouse credential */
    public void deactivateWarehouseCredentials(String login, int deviceId) {
        master.dsl()
                .update(ALMOX_CRED_API)
                .set(ALMOX_CRED_API.CK_ATIVO, false)
                .where(ALMOX_CRED_API.DS_LOGIN.eq(login))
                .and(ALMOX_CRED_API.FK_DISPOSITIVO.eq(deviceId))
                .execute();
    }

    public void insertWarehouseCredential(
            String hash, String login, String tenant, int deviceId, OffsetDateTime expiresAt) {
        var c = ALMOX_CRED_API;
        master.dsl()
                .insertInto(c)
                .set(c.DS_HASH, hash)
                .set(c.DS_LOGIN, login)
                .set(c.DS_TENANT, tenant)
                .set(c.FK_DISPOSITIVO, deviceId)
                .set(c.DT_EXPIRA, expiresAt)
                .execute();
    }
}

package com.projecterp.ponto.dao.fiscal;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.AFD_CONFIG_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.AFD_REPP_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01311;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.REPS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.greatest;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;

import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * The ARP of the REP-P (afd_repp_api, afd_config_api), the physical clocks known from the AFD import (reps_api) and the
 * old WEB/APK punches (hs_tb_01311/hs_tb_01310) that migrate once to the establishment series. The NSR lock and the
 * sequence hold by the caller's transaction (ClockingService/ArpRecordService); afd_repp_api accepts no UPDATE/DELETE.
 */
@Repository
@RequiredArgsConstructor
public class ArpDAO {
    /** the REP-P configuration has one row */
    private static final int CONFIG_ID = 1;

    /** origin prefix of the old WEB/APK punches migrated into the ARP */
    public static final String LEGACY_ORIGIN = "legado:";

    public static final List<String> LEGACY_SERIES = List.of("WEB", "APK");

    private final TenantDsl tenant;

    /** REP-P configuration: INPI registration, responsible CPF, place of work */
    public record ConfigRow(String inpi, String responsibleCpf, String location) {}

    /** the company of the employee (or a company): document fields and the CNO (CNO, CAEPF or the old CEI) */
    public record CompanyRow(Integer id, String name, String cnpj, String cpf, String cno) {}

    /** a record to write in the ARP (one line of the AFD) */
    public record ArpRecord(
            String serial,
            long nsr,
            short type,
            LocalDateTime reference,
            String cpf,
            String line,
            String hash,
            String key,
            String collector,
            Boolean offline,
            LocalDateTime recordedAt,
            String origin) {}

    /** a stored record of the ARP */
    public record RecordRow(long nsr, short type, LocalDateTime reference, String line) {}

    /** a type 7 record (punch) for the receipt: cpf, hash, punch and recording time */
    public record ReceiptPunchRow(String cpf, String hash, LocalDateTime punchTime, LocalDateTime recordedAt) {}

    /** an old WEB/APK raw punch: series, NSR, punch and recording time, CPF digits */
    public record LegacyPunchRow(
            String serial, String nsr, LocalDateTime punchTime, LocalDateTime recordedAt, String cpf) {}

    /** who received an old WEB/APK punch: series, NSR, employee */
    public record LegacyLinkRow(String serial, String nsr, Integer employeeId) {}

    /** an employee with the documents of his company (to find the establishment of an old punch) */
    public record PersonCompanyRow(
            Integer employeeId, String name, String cpf, String companyCnpj, String companyCpf) {}

    /* ---------------- clocks known from the AFD import ---------------- */
    public void upsertClock(String serial, String type, String cnpj, String companyName) {
        var r = REPS_API;
        tenant.dsl()
                .insertInto(r)
                .set(r.DS_SERIE, serial)
                .set(r.DS_TIPO, type)
                .set(r.DS_CNPJ, cnpj)
                .set(r.DS_RAZAO, companyName)
                .onConflict(r.DS_SERIE)
                .doUpdate()
                .set(r.DS_TIPO, type)
                .set(r.DS_CNPJ, coalesce(org.jooq.impl.DSL.val(cnpj), r.DS_CNPJ))
                .set(r.DS_RAZAO, coalesce(org.jooq.impl.DSL.val(companyName), r.DS_RAZAO))
                .set(r.DT_ULTIMA, currentLocalDateTime())
                .set(r.NM_IMPORTACOES, r.NM_IMPORTACOES.plus(1))
                .execute();
    }

    /** series -> type (REP-C | REP-1510) of the known clocks */
    public Map<String, String> clockTypes() {
        return tenant.dsl().select(REPS_API.DS_SERIE, REPS_API.DS_TIPO).from(REPS_API).fetch().stream()
                .collect(Collectors.toMap(
                        r -> String.valueOf(r.value1()), r -> String.valueOf(r.value2()), (a, b) -> b));
    }

    /* ---------------- configuration ---------------- */
    public ConfigRow config() {
        var c = AFD_CONFIG_API;
        return tenant.dsl()
                .select(c.NM_INPI, c.DS_CPF_RESP, c.DS_LOCAL)
                .from(c)
                .where(c.PK_ID.eq(CONFIG_ID))
                .fetchOne(r -> new ConfigRow(r.value1(), r.value2(), r.value3()));
    }

    public void saveConfig(String inpi, String cpf, String location, String by) {
        var c = AFD_CONFIG_API;
        tenant.dsl()
                .insertInto(c)
                .set(c.PK_ID, CONFIG_ID)
                .set(c.NM_INPI, inpi)
                .set(c.DS_CPF_RESP, cpf)
                .set(c.DS_LOCAL, location)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, by)
                .onConflict(c.PK_ID)
                .doUpdate()
                .set(c.NM_INPI, inpi)
                .set(c.DS_CPF_RESP, cpf)
                .set(c.DS_LOCAL, location)
                .set(c.DT_ALTERADO, currentLocalDateTime())
                .set(c.DS_ALTERADO_POR, by)
                .execute();
    }

    /* ---------------- establishments ---------------- */
    private static Field<String> cno() {
        var e = HS_TB_01050;
        return coalesce(nullif(e.DS_CNO_API, ""), nullif(e.DS_CAEPF_API, ""), e.DS_CEI_TB_01050);
    }

    /** the company of the employee's registration; null without company */
    public CompanyRow companyOfEmployee(int employeeId) {
        var e = HS_TB_01050;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(e.PK_ID_TB_01050, e.DS_RZ_TB_01050, e.DS_CNPJ_TB_01050, e.DS_CPF_TB_01050, cno())
                .from(p)
                .join(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(employeeId))
                .fetchOne(r -> new CompanyRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** a company by id (null when it does not exist) */
    public CompanyRow company(int companyId) {
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(e.PK_ID_TB_01050, e.DS_RZ_TB_01050, e.DS_CNPJ_TB_01050, e.DS_CPF_TB_01050, cno())
                .from(e)
                .where(e.PK_ID_TB_01050.eq(companyId))
                .fetchOne(r -> new CompanyRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /** every company, by id */
    public List<CompanyRow> companies() {
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(e.PK_ID_TB_01050, e.DS_RZ_TB_01050, e.DS_CNPJ_TB_01050, e.DS_CPF_TB_01050, cno())
                .from(e)
                .orderBy(e.PK_ID_TB_01050)
                .fetch(r -> new CompanyRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    /* ---------------- NSR and records ---------------- */
    /** next NSR of the establishment (call with the series lock, inside the transaction) */
    public long nextNsr(String serial) {
        var a = AFD_REPP_API;
        var m = HS_TB_01311;
        Field<Long> arp = select(coalesce(max(a.NM_NSR), inline(0L)))
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .asField();
        Field<Long> raw = select(coalesce(max(m.NM_NSR_TB_01311.cast(SQLDataType.BIGINT)), inline(0L)))
                .from(m)
                .where(m.NM_SER_TB_01311.eq(serial))
                .asField();
        Long n = tenant.dsl().select(greatest(arp, raw).plus(1)).fetchOne(0, Long.class);
        return n == null ? 1 : n;
    }

    public void insertRecord(ArpRecord r) {
        var a = AFD_REPP_API;
        tenant.dsl()
                .insertInto(a)
                .set(a.DS_SERIE, r.serial())
                .set(a.NM_NSR, r.nsr())
                .set(a.NM_TIPO, r.type())
                .set(a.DT_REF, r.reference())
                .set(a.DS_CPF, r.cpf())
                .set(a.DS_LINHA, r.line())
                .set(a.DS_HASH, r.hash())
                .set(a.DS_CHAVE, r.key())
                .set(a.DS_COLETOR, r.collector())
                .set(a.CK_OFFLINE, r.offline())
                .set(a.DT_GRAVADO, r.recordedAt())
                .set(a.DS_ORIGEM, r.origin())
                .execute();
    }

    /**
     * the database clock at THIS moment, to the second (recording time of the ARP records): clock_timestamp(), not the
     * transaction start, so a record written after waiting for the NSR lock of the series never gets a recording time
     * earlier than the record that held the lock (as the ARP has always been written)
     */
    static final Field<LocalDateTime> CLOCK_NOW =
            org.jooq.impl.DSL.field("date_trunc('second', clock_timestamp())::timestamp", SQLDataType.LOCALDATETIME);

    public LocalDateTime now() {
        LocalDateTime t = tenant.dsl().select(CLOCK_NOW).fetchOne(0, LocalDateTime.class);
        return t == null ? null : t.truncatedTo(ChronoUnit.SECONDS);
    }

    public boolean hasRecords(String serial) {
        return tenant.dsl().fetchExists(AFD_REPP_API, AFD_REPP_API.DS_SERIE.eq(serial));
    }

    /** the key of the last record of a type (2 employer, 5 employee with the CPF) */
    public String lastKey(String serial, short type, String cpf) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(a.DS_CHAVE)
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .and(a.NM_TIPO.eq(type))
                .and(cpf == null ? org.jooq.impl.DSL.noCondition() : a.DS_CPF.eq(cpf))
                .orderBy(a.NM_NSR.desc())
                .limit(1)
                .fetchOptional(a.DS_CHAVE)
                .orElse(null);
    }

    /** a record of the type exists? (to tell "no record yet" from a null key) */
    public boolean hasType(String serial, short type, String cpf) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .fetchExists(
                        a,
                        a.DS_SERIE
                                .eq(serial)
                                .and(a.NM_TIPO.eq(type))
                                .and(cpf == null ? org.jooq.impl.DSL.noCondition() : a.DS_CPF.eq(cpf)));
    }

    /** hash of the last type 7 record (chained hash); null when there is none */
    public String lastPunchHash(String serial) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(a.DS_HASH)
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .and(a.NM_TIPO.eq((short) 7))
                .orderBy(a.NM_NSR.desc())
                .limit(1)
                .fetchOptional(a.DS_HASH)
                .orElse(null);
    }

    /** the last type 7 record exists? */
    public boolean hasPunch(String serial) {
        return hasType(serial, (short) 7, null);
    }

    /* ---------------- old WEB/APK punches ---------------- */
    public List<LegacyPunchRow> legacyPunches() {
        var m = HS_TB_01311;
        return tenant.dsl()
                .select(
                        m.NM_SER_TB_01311,
                        m.NM_NSR_TB_01311,
                        m.DT_MARC_TB_01311,
                        coalesce(m.DT_GRAV_TB_01311, m.DT_MARC_TB_01311),
                        coalesce(nullif(m.CPF, ""), nullif(m.NM_CPF, ""), inline("")))
                .from(m)
                .where(m.NM_SER_TB_01311.in(LEGACY_SERIES))
                .fetch(r -> new LegacyPunchRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5().replaceAll("[^0-9]", "")));
    }

    public List<LegacyLinkRow> legacyLinks() {
        var t = HS_TB_01310;
        return tenant.dsl()
                .select(t.NM_SER_01310, t.NM_NSR_01310, t.FK_FUNC_01170)
                .from(t)
                .where(t.NM_SER_01310.in(LEGACY_SERIES))
                .and(t.NM_NSR_01310.isNotNull())
                .orderBy(coalesce(t.CK_EXCL_01310, inline(false)), t.PK_ID_01310)
                .fetch(r -> new LegacyLinkRow(r.value1(), r.value2(), r.value3()));
    }

    public List<PersonCompanyRow> peopleWithCompany() {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        var f = HS_TB_01175;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        f.DS_CPF_NUMERO,
                        e.DS_CNPJ_TB_01050,
                        e.DS_CPF_TB_01050)
                .from(p)
                .join(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(f)
                .on(f.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .fetch(r -> new PersonCompanyRow(
                        r.value1(),
                        r.value2(),
                        r.value3() == null ? "" : r.value3().replaceAll("[^0-9]", ""),
                        r.value4(),
                        r.value5()));
    }

    /** type 7 records of the establishment that did not come from the migration */
    public int newPunchCount(String serial) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .fetchCount(
                        a,
                        a.DS_SERIE
                                .eq(serial)
                                .and(a.NM_TIPO.eq((short) 7))
                                .and(a.DS_ORIGEM.isNull().or(a.DS_ORIGEM.notLike(LEGACY_ORIGIN + "%"))));
    }

    public boolean originExists(String origin) {
        return tenant.dsl().fetchExists(AFD_REPP_API, AFD_REPP_API.DS_ORIGEM.eq(origin));
    }

    /** old WEB/APK punches that never entered an establishment ARP */
    public int legacyOutsideCount() {
        var m = HS_TB_01311;
        var a = AFD_REPP_API;
        return tenant.dsl()
                .fetchCount(
                        m,
                        m.NM_SER_TB_01311
                                .in(LEGACY_SERIES)
                                .andNotExists(selectOne()
                                        .from(a)
                                        .where(a.DS_ORIGEM.eq(inline(LEGACY_ORIGIN)
                                                .concat(m.NM_SER_TB_01311)
                                                .concat(inline(":"))
                                                .concat(m.NM_NSR_TB_01311)))));
    }

    /* ---------------- AFD of the REP-P ---------------- */
    public List<RecordRow> records(String serial) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(a.NM_NSR, a.NM_TIPO, a.DT_REF, a.DS_LINHA)
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .orderBy(a.NM_NSR)
                .fetch(r -> new RecordRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /* ---------------- receipt (art. 79/80) ---------------- */
    public ReceiptPunchRow receiptPunch(String serial, long nsr) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(a.DS_CPF, a.DS_HASH, a.DT_REF, a.DT_GRAVADO)
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .and(a.NM_NSR.eq(nsr))
                .and(a.NM_TIPO.eq((short) 7))
                .fetchOne(r -> new ReceiptPunchRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** the key of the type 2 (employer) or 5 (employee, by CPF) record in force before the NSR */
    public String keyBefore(String serial, long nsr, short type, String cpf) {
        var a = AFD_REPP_API;
        return tenant.dsl()
                .select(a.DS_CHAVE)
                .from(a)
                .where(a.DS_SERIE.eq(serial))
                .and(a.NM_TIPO.eq(type))
                .and(cpf == null ? org.jooq.impl.DSL.noCondition() : a.DS_CPF.eq(cpf))
                .and(a.NM_NSR.lt(nsr))
                .orderBy(a.NM_NSR.desc())
                .limit(1)
                .fetchOptional(a.DS_CHAVE)
                .orElse(null);
    }
}

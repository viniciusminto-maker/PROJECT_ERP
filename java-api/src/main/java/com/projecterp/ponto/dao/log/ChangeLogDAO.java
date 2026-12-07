package com.projecterp.ponto.dao.log;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01130;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01981;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_02020;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.LOG_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.SOLICITACOES_API;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.log.LogDTO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.TableField;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * The change log of each tenant (log_api) and the system operations log (hs_tb_01981): the snapshot of an edited
 * registration (before and after), the insert, and the screens' queries (page of 100, CSV up to 50,000 rows).
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ChangeLogDAO {
    public static final int PAGE_SIZE = 100;
    public static final int CSV_LIMIT = 50_000;

    private static final TypeReference<Map<String, List<String>>> CHANGES = new TypeReference<>() {};

    /** a registration compared field by field: its table and primary key */
    private record Snapshotted(Table<Record> table, TableField<Record, Integer> key) {}

    /** table name (as stored in ds_tabela) -> the generated table and its key */
    private static final Map<String, Snapshotted> SNAPSHOT_TABLES = Map.of(
            "hs_tb_01170", new Snapshotted(HS_TB_01170, HS_TB_01170.PK_ID_HS_TB_01170),
            "hs_tb_01050", new Snapshotted(HS_TB_01050, HS_TB_01050.PK_ID_TB_01050),
            "hs_tb_01140", new Snapshotted(HS_TB_01140, HS_TB_01140.PK_ID_01140),
            "hs_tb_01120", new Snapshotted(HS_TB_01120, HS_TB_01120.PK_ID_01120),
            "hs_tb_01100", new Snapshotted(HS_TB_01100, HS_TB_01100.PK_ID_01100),
            "hs_tb_02020", new Snapshotted(HS_TB_02020, HS_TB_02020.PK_ID_02020),
            "hs_tb_01130", new Snapshotted(HS_TB_01130, HS_TB_01130.PK_ID_01130),
            "epi_material_api", new Snapshotted(EPI_MATERIAL_API, EPI_MATERIAL_API.ID));

    private final TenantDsl tenant;
    private final JsonMapper json;

    /* ---------------- writing ---------------- */

    /** the whole row of a registration (column -> value), or null when it does not exist */
    public Map<String, Object> snapshot(String table, int id) {
        Snapshotted s = SNAPSHOT_TABLES.get(table);
        if (s == null) return null;
        // every column of the table as the database has it (SELECT *), in its order: the comparison sees them all
        Record r = tenant.dsl()
                .select(DSL.asterisk())
                .from(s.table())
                .where(s.key().eq(id))
                .fetchOne();
        return r == null ? null : new LinkedHashMap<>(r.intoMap());
    }

    /** the person of an app solicitation (approve/reject: the person comes from the solicitation, not the body) */
    public Integer solicitationPerson(int id) {
        return tenant.dsl()
                .select(SOLICITACOES_API.FK_PESSOA)
                .from(SOLICITACOES_API)
                .where(SOLICITACOES_API.PK_ID.eq(id))
                .fetchOne(SOLICITACOES_API.FK_PESSOA);
    }

    public void insert(LogDTO.ChangeRecord r) {
        tenant.dsl()
                .insertInto(LOG_API)
                .set(LOG_API.DS_LOGIN, r.login())
                .set(LOG_API.DS_IP, r.ip())
                .set(LOG_API.DS_MODULO, r.module())
                .set(LOG_API.DS_ACAO, r.action())
                .set(LOG_API.DS_METODO, r.method())
                .set(LOG_API.DS_ROTA, r.route())
                .set(LOG_API.DS_TABELA, r.table())
                .set(LOG_API.DS_REGISTRO, r.record())
                .set(LOG_API.FK_PESSOA, r.personId())
                .set(
                        LOG_API.JS_MUDANCAS,
                        r.changes() == null ? null : JSONB.valueOf(json.writeValueAsString(r.changes())))
                .set(LOG_API.JS_DADOS, r.data() == null ? null : JSONB.valueOf(r.data()))
                .execute();
    }

    /* ---------------- change log queries ---------------- */

    private static Condition changeConditions(LogDTO.ChangeFilter f) {
        List<Condition> c = new ArrayList<>();
        if (f.from() != null) c.add(LOG_API.DT_QUANDO.ge(f.from().atStartOfDay()));
        if (f.to() != null) c.add(LOG_API.DT_QUANDO.lt(f.to().plusDays(1).atStartOfDay()));
        if (f.module() != null) c.add(LOG_API.DS_MODULO.eq(f.module()));
        if (f.action() != null) c.add(LOG_API.DS_ACAO.eq(f.action()));
        if (f.user() != null) c.add(LOG_API.DS_LOGIN.eq(f.user()));
        if (f.personId() != null) c.add(LOG_API.FK_PESSOA.eq(f.personId()));
        if (f.text() != null) {
            String like = "%" + f.text() + "%";
            c.add(LOG_API.DS_ROTA
                    .likeIgnoreCase(like)
                    .or(LOG_API.JS_MUDANCAS.cast(SQLDataType.VARCHAR).likeIgnoreCase(like))
                    .or(LOG_API.JS_DADOS.cast(SQLDataType.VARCHAR).likeIgnoreCase(like)));
        }
        return DSL.and(c);
    }

    public long changeCount(LogDTO.ChangeFilter f) {
        return tenant.dsl().fetchCount(LOG_API, changeConditions(f));
    }

    public List<LogDTO.ChangeEntry> changes(LogDTO.ChangeFilter f, int limit, int offset) {
        return tenant.dsl()
                .select(
                        LOG_API.PK_ID,
                        LOG_API.DT_QUANDO,
                        LOG_API.DS_LOGIN,
                        LOG_API.DS_IP,
                        LOG_API.DS_MODULO,
                        LOG_API.DS_ACAO,
                        LOG_API.DS_METODO,
                        LOG_API.DS_ROTA,
                        LOG_API.DS_TABELA,
                        LOG_API.DS_REGISTRO,
                        LOG_API.FK_PESSOA,
                        HS_TB_01170.DS_NOME_HS_TB_01170,
                        HS_TB_01170.NM_CODCH_HS_TB_01170,
                        LOG_API.JS_MUDANCAS,
                        LOG_API.JS_DADOS)
                .from(LOG_API)
                .leftJoin(HS_TB_01170)
                .on(HS_TB_01170.PK_ID_HS_TB_01170.eq(LOG_API.FK_PESSOA))
                .where(changeConditions(f))
                .orderBy(LOG_API.PK_ID.desc())
                .limit(limit)
                .offset(offset)
                .fetch(r -> new LogDTO.ChangeEntry(
                        r.get(LOG_API.PK_ID),
                        r.get(LOG_API.DT_QUANDO),
                        r.get(LOG_API.DS_LOGIN),
                        r.get(LOG_API.DS_IP),
                        r.get(LOG_API.DS_MODULO),
                        r.get(LOG_API.DS_ACAO),
                        r.get(LOG_API.DS_METODO),
                        r.get(LOG_API.DS_ROTA),
                        r.get(LOG_API.DS_TABELA),
                        r.get(LOG_API.DS_REGISTRO),
                        r.get(LOG_API.FK_PESSOA),
                        r.get(HS_TB_01170.DS_NOME_HS_TB_01170),
                        r.get(HS_TB_01170.NM_CODCH_HS_TB_01170),
                        changesOf(r.get(LOG_API.JS_MUDANCAS)),
                        nodeOf(r.get(LOG_API.JS_DADOS))));
    }

    public List<String> modules() {
        return distinct(LOG_API.DS_MODULO, LOG_API);
    }

    public List<String> users() {
        return distinct(LOG_API.DS_LOGIN, LOG_API);
    }

    /* ---------------- system log queries ---------------- */

    private static Condition containsIgnoringCase(Field<String> column, String value) {
        // the Saturno columns use a non-deterministic collation: LIKE only works under COLLATE "C" (lower() for case)
        return DSL.lower(column).collate("C").like("%" + value.toLowerCase(Locale.ROOT) + "%");
    }

    private static Condition systemConditions(LogDTO.SystemFilter f) {
        List<Condition> c = new ArrayList<>();
        if (f.from() != null) c.add(HS_TB_01981.DT_DATA_TB_01981.ge(f.from().atStartOfDay()));
        if (f.to() != null)
            c.add(HS_TB_01981.DT_DATA_TB_01981.lt(f.to().plusDays(1).atStartOfDay()));
        if (f.type() != null) c.add(containsIgnoringCase(HS_TB_01981.DS_TIP_TB_01981, f.type()));
        if (f.table() != null) c.add(containsIgnoringCase(HS_TB_01981.DS_TAB_TB_01981, f.table()));
        if (f.observation() != null) c.add(containsIgnoringCase(HS_TB_01981.DS_OBS_TB_01981, f.observation()));
        if (f.login() != null) c.add(containsIgnoringCase(HS_TB_01981.DS_LOGIN_API, f.login()));
        if (f.ip() != null) c.add(containsIgnoringCase(HS_TB_01981.DS_IP_API, f.ip()));
        if (f.user() != null) c.add(containsIgnoringCase(HS_TB_01981.FK_IDU_TB_01030, f.user()));
        if (f.id() != null) c.add(HS_TB_01981.PK_ID_TB_01981.eq(f.id()));
        return DSL.and(c);
    }

    public long systemCount(LogDTO.SystemFilter f) {
        return tenant.dsl().fetchCount(HS_TB_01981, systemConditions(f));
    }

    public List<LogDTO.SystemEntry> system(LogDTO.SystemFilter f, int limit, int offset) {
        return tenant.dsl()
                .selectFrom(HS_TB_01981)
                .where(systemConditions(f))
                .orderBy(HS_TB_01981.PK_ID_TB_01981.desc())
                .limit(limit)
                .offset(offset)
                .fetch(r -> new LogDTO.SystemEntry(
                        r.get(HS_TB_01981.PK_ID_TB_01981),
                        r.get(HS_TB_01981.DT_DATA_TB_01981),
                        r.get(HS_TB_01981.DS_TIP_TB_01981),
                        r.get(HS_TB_01981.DS_TAB_TB_01981),
                        r.get(HS_TB_01981.DS_OBS_TB_01981),
                        r.get(HS_TB_01981.DS_LOGIN_API),
                        r.get(HS_TB_01981.DS_IP_API),
                        r.get(HS_TB_01981.FK_IDU_TB_01030)));
    }

    public List<String> systemTypes() {
        return distinct(HS_TB_01981.DS_TIP_TB_01981, HS_TB_01981);
    }

    /* ---------------- helpers ---------------- */

    private List<String> distinct(Field<String> column, Table<?> table) {
        return tenant.dsl().selectDistinct(column).from(table).orderBy(column).fetch(column);
    }

    private Map<String, List<String>> changesOf(JSONB value) {
        return value == null ? null : json.readValue(value.data(), CHANGES);
    }

    private JsonNode nodeOf(JSONB value) {
        return value == null ? null : json.readTree(value.data());
    }
}

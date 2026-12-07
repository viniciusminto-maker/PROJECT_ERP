package com.projecterp.ponto.dao.solicitations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.SOLICITACOES_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.localDateTimeSub;
import static org.jooq.impl.DSL.lower;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.solicitations.SolicitationDTO;
import com.projecterp.ponto.model.Solicitation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.SelectFieldOrAsterisk;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * The app solicitations in the tenant base (solicitacoes_api, structure in db/base V2, values stored as today: PENDENTE, MARCACAO...; the API answers the English names).
 * The status changes are conditional on the current status: they answer false when somebody else changed it first.
 * jOOQ only; the transaction is the service's (the approval joins the timesheet's).
 */
@Repository
@RequiredArgsConstructor
public class SolicitationsDAO {
    /** origin written on the requests made by the app */
    private static final String ORIGIN_APP = "app";

    /** who cancelled: the employee himself */
    private static final String CANCELLED_BY_EMPLOYEE = "colaborador (app)";

    /** the employee's list: pending ones plus the last 90 days, at most 60 */
    private static final int EMPLOYEE_DAYS = 90;

    private static final int EMPLOYEE_LIMIT = 60;
    private static final int HR_LIMIT = 300;

    private final TenantDsl tenant;
    private final JsonMapper json;

    /** a solicitation to decide (the employee's company for the caller's scope) */
    public record SolicitationRow(
            long id,
            int person,
            Integer company,
            Solicitation.Type type,
            LocalDate day,
            LocalDate until,
            List<String> hours,
            Solicitation.Status status,
            Integer sourceEvent) {}

    /** the employee exists and is not deleted */
    public boolean activeEmployee(int person) {
        return tenant.dsl()
                .fetchExists(
                        HS_TB_01170,
                        HS_TB_01170
                                .PK_ID_HS_TB_01170
                                .eq(person)
                                .and(coalesce(HS_TB_01170.CK_EXCL_01170, inline(false))
                                        .isFalse()));
    }

    /** "code – description" of the event, or null when it does not exist */
    public String eventDescription(int event) {
        return tenant.dsl()
                .select(HS_TB_01100.CD_COD_01100, HS_TB_01100.DS_DESC_01100)
                .from(HS_TB_01100)
                .where(HS_TB_01100.PK_ID_01100.eq(event))
                .fetchOne(r -> r.value1() + " – " + (r.value2() == null ? "" : r.value2()));
    }

    public boolean samePendingExists(int person, Solicitation.Type type, LocalDate day) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                .fetchExists(
                        s,
                        s.FK_PESSOA
                                .eq(person)
                                .and(s.DS_TIPO.eq(type.db()))
                                .and(s.DT_DIA.eq(day))
                                .and(s.DS_STATUS.eq(Solicitation.Status.PENDING.db())));
    }

    public long insert(Solicitation.NewSolicitation n, String eventDescription) {
        var s = SOLICITACOES_API;
        Integer id = tenant.dsl()
                .insertInto(s)
                .set(s.FK_PESSOA, (int) n.person())
                .set(s.DS_TIPO, n.type().db())
                // the status written explicitly, without depending on the column default
                .set(s.DS_STATUS, Solicitation.Status.PENDING.db())
                .set(s.DT_DIA, n.day())
                .set(s.DT_ATE, n.until())
                .set(s.JS_HORAS, n.hours().isEmpty() ? null : JSONB.valueOf(json.writeValueAsString(n.hours())))
                .set(s.DS_MOTIVO, n.reason())
                .set(s.BL_FOTO, n.photo() == null ? null : n.photo().bytes())
                .set(s.DS_FOTO_TIPO, n.photo() == null ? null : n.photo().type())
                .set(s.DS_ORIGEM, ORIGIN_APP)
                .set(s.NR_EVENTO_ORIGEM, n.event() == null ? null : n.event().intValue())
                .set(s.DS_EVENTO_ORIGEM, eventDescription)
                .returningResult(s.PK_ID)
                .fetchOne(s.PK_ID);
        return id == null ? 0 : id;
    }

    /** the employee's requests: pending ones and the last 90 days, newest first, at most 60 */
    public List<SolicitationDTO> ofEmployee(int person) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                .select(columns())
                .from(s)
                .where(s.FK_PESSOA.eq(person))
                .and(s.DS_STATUS
                        .eq(Solicitation.Status.PENDING.db())
                        .or(s.DT_CRIADO.gt(localDateTimeSub(currentLocalDateTime(), EMPLOYEE_DAYS, DatePart.DAY))))
                .orderBy(s.PK_ID.desc())
                .limit(EMPLOYEE_LIMIT)
                .fetch(r -> dto(r, false));
    }

    /** the HR queue: status (null = all), name or badge, the caller's companies; pending first, at most 300 */
    public List<SolicitationDTO> list(String status, String search, Collection<Integer> companies) {
        var s = SOLICITACOES_API;
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        Condition c = PersonConditions.companyScope(p, companies);
        if (status != null) c = c.and(s.DS_STATUS.eq(statusDb(status)));
        if (!search.isEmpty()) {
            String like = "%" + search.toLowerCase(Locale.ROOT) + "%";
            c = c.and(lower(p.DS_NOME_HS_TB_01170)
                    .collate("C")
                    .like(like)
                    .or(p.NM_CODCH_HS_TB_01170.cast(String.class).like(like)));
        }
        List<SelectFieldOrAsterisk> fields = new ArrayList<>(columns());
        fields.add(p.DS_NOME_HS_TB_01170);
        fields.add(p.NM_CODCH_HS_TB_01170);
        fields.add(p.NM_CODF_HS_TB_01170);
        fields.add(coalesce(nullif(e.DS_NM_TB_01050, ""), e.DS_RZ_TB_01050).as("company"));
        return tenant.dsl()
                .select(fields)
                .from(s)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(s.FK_PESSOA))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(c)
                .orderBy(
                        when(s.DS_STATUS.eq(Solicitation.Status.PENDING.db()), inline(0))
                                .otherwise(inline(1)),
                        s.PK_ID.desc())
                .limit(HR_LIMIT)
                .fetch(r -> dto(r, true));
    }

    /** pending requests in the caller's companies */
    public long pending(Collection<Integer> companies) {
        var s = SOLICITACOES_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .selectCount()
                .from(s)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(s.FK_PESSOA))
                .where(s.DS_STATUS.eq(Solicitation.Status.PENDING.db()))
                .and(PersonConditions.companyScope(p, companies))
                .fetchOne(0, Long.class);
    }

    public SolicitationRow find(long id) {
        var s = SOLICITACOES_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        s.FK_PESSOA,
                        p.FK_EMPR_HS_TB_01170,
                        s.DS_TIPO,
                        s.DT_DIA,
                        s.DT_ATE,
                        s.JS_HORAS,
                        s.DS_STATUS,
                        s.NR_EVENTO_ORIGEM)
                .from(s)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(s.FK_PESSOA))
                .where(s.PK_ID.eq((int) id))
                .fetchOne(r -> new SolicitationRow(
                        id,
                        r.value1(),
                        r.value2(),
                        Solicitation.Type.fromDb(r.value3()),
                        r.value4(),
                        r.value5(),
                        hours(r.value6()),
                        Solicitation.Status.fromDb(r.value7()),
                        r.value8()));
    }

    public Solicitation.Photo photo(long id) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                .select(s.BL_FOTO, s.DS_FOTO_TIPO)
                .from(s)
                .where(s.PK_ID.eq((int) id))
                .fetchOptional()
                .filter(r -> r.value1() != null)
                .map(r -> new Solicitation.Photo(r.value1(), r.value2() == null ? "image/jpeg" : r.value2()))
                .orElse(null);
    }

    public boolean cancelByEmployee(long id, int person) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                        .update(s)
                        .set(s.DS_STATUS, Solicitation.Status.CANCELLED.db())
                        .set(s.DT_DECIDIDO, currentLocalDateTime())
                        .set(s.DS_DECIDIDO_POR, CANCELLED_BY_EMPLOYEE)
                        .where(s.PK_ID.eq((int) id))
                        .and(s.FK_PESSOA.eq(person))
                        .and(s.DS_STATUS.eq(Solicitation.Status.PENDING.db()))
                        .execute()
                > 0;
    }

    public boolean reject(long id, String answer, String who) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                        .update(s)
                        .set(s.DS_STATUS, Solicitation.Status.REJECTED.db())
                        .set(s.DS_RESPOSTA, answer)
                        .set(s.DT_DECIDIDO, currentLocalDateTime())
                        .set(s.DS_DECIDIDO_POR, who)
                        .where(s.PK_ID.eq((int) id))
                        .and(s.DS_STATUS.eq(Solicitation.Status.PENDING.db()))
                        .execute()
                > 0;
    }

    /** PENDING -> APPLYING (two HR users at once: the second one waits for the row and finds it answered) */
    public boolean reserve(long id) {
        var s = SOLICITACOES_API;
        return tenant.dsl()
                        .update(s)
                        .set(s.DS_STATUS, Solicitation.Status.APPLYING.db())
                        .where(s.PK_ID.eq((int) id))
                        .and(s.DS_STATUS.eq(Solicitation.Status.PENDING.db()))
                        .execute()
                > 0;
    }

    public void finishApproval(long id, String result, String answer, String who) {
        var s = SOLICITACOES_API;
        tenant.dsl()
                .update(s)
                .set(s.DS_STATUS, Solicitation.Status.APPROVED.db())
                .set(s.DS_RESULTADO, result)
                .set(s.DS_RESPOSTA, answer.isEmpty() ? null : answer)
                .set(s.DT_DECIDIDO, currentLocalDateTime())
                .set(s.DS_DECIDIDO_POR, who)
                .where(s.PK_ID.eq((int) id))
                .execute();
    }

    /* ------------------------------------------------------------------ helpers */

    private static List<SelectFieldOrAsterisk> columns() {
        var s = SOLICITACOES_API;
        return List.of(
                s.PK_ID,
                s.FK_PESSOA,
                s.DS_TIPO,
                s.DT_DIA,
                s.DT_ATE,
                s.JS_HORAS,
                s.DS_MOTIVO,
                s.BL_FOTO.isNotNull().as("has_photo"),
                s.DS_STATUS,
                s.DS_RESPOSTA,
                s.DS_RESULTADO,
                s.DT_CRIADO,
                s.DT_DECIDIDO,
                s.DS_DECIDIDO_POR,
                s.NR_EVENTO_ORIGEM,
                s.DS_EVENTO_ORIGEM);
    }

    private SolicitationDTO dto(Record r, boolean withPerson) {
        var s = SOLICITACOES_API;
        var p = HS_TB_01170;
        return new SolicitationDTO(
                r.get(s.PK_ID),
                r.get(s.FK_PESSOA),
                typeApi(r.get(s.DS_TIPO)),
                r.get(s.DT_DIA),
                r.get(s.DT_ATE),
                hours(r.get(s.JS_HORAS)),
                r.get(s.DS_MOTIVO),
                Boolean.TRUE.equals(r.get(DSL.field(DSL.name("has_photo"), Boolean.class))),
                statusApi(r.get(s.DS_STATUS)),
                r.get(s.DS_RESPOSTA),
                r.get(s.DS_RESULTADO),
                r.get(s.DT_CRIADO),
                r.get(s.DT_DECIDIDO),
                r.get(s.DS_DECIDIDO_POR),
                r.get(s.NR_EVENTO_ORIGEM),
                r.get(s.DS_EVENTO_ORIGEM),
                withPerson ? r.get(p.DS_NOME_HS_TB_01170) : null,
                withPerson ? r.get(p.NM_CODCH_HS_TB_01170) : null,
                withPerson ? r.get(p.NM_CODF_HS_TB_01170) : null,
                withPerson ? r.get(DSL.field(DSL.name("company"), String.class)) : null);
    }

    /** the requested hours (jsonb array of "HH:MM"), trimmed; empty when none */
    private List<String> hours(JSONB value) {
        List<String> out = new ArrayList<>();
        if (value == null || value.data() == null) return out;
        JsonNode node = json.readTree(value.data());
        if (node.isArray()) node.forEach(h -> out.add(h.asString("").trim()));
        return out;
    }

    /** a status filter sent to the API (English name) as the stored value; an unknown value matches nothing */
    private static String statusDb(String status) {
        Solicitation.Status st = Solicitation.Status.from(status);
        return st == null ? status : st.db();
    }

    /** the stored type as the API answers it (English name; an unknown stored value goes as it is) */
    private static String typeApi(String stored) {
        Solicitation.Type t = Solicitation.Type.fromDb(stored);
        return t == null ? stored : t.name();
    }

    /** the stored status as the API answers it */
    private static String statusApi(String stored) {
        Solicitation.Status st = Solicitation.Status.fromDb(stored);
        return st == null ? stored : st.name();
    }
}

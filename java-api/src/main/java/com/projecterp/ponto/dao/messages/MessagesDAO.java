package com.projecterp.ponto.dao.messages;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.MSG_PESSOAS_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDate;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.falseCondition;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Record;
import org.springframework.stereotype.Repository;

/*
 * Messages to an employee in the app (msg_pessoas_api, created by the Flyway migration db/base/V5) in the session's
 * tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class MessagesDAO {
    /** stored mode of a message shown only until it is read (msg_pessoas_api.ds_modo) */
    private static final String ONCE = "uma_vez";

    private final TenantDsl tenant;

    public record MessageRow(
            Integer id,
            Integer personId,
            String text,
            String mode,
            LocalDate start,
            LocalDate end,
            Boolean active,
            LocalDateTime createdAt,
            String createdBy,
            LocalDateTime readAt,
            Integer views,
            Integer durationSeconds) {}

    /** a person's company: found = true when the person exists */
    public record PersonCompany(boolean found, Integer companyId) {}

    private static MessageRow row(Record r) {
        var m = MSG_PESSOAS_API;
        return new MessageRow(
                r.get(m.PK_ID),
                r.get(m.FK_PESSOA),
                r.get(m.DS_TEXTO),
                r.get(m.DS_MODO),
                r.get(m.DT_INICIO),
                r.get(m.DT_FIM),
                r.get(m.CK_ATIVO),
                r.get(m.DT_CRIADO),
                r.get(m.DS_CRIADO_POR),
                r.get(m.DT_LIDA),
                r.get(m.NM_EXIBICOES),
                r.get(m.NM_DURACAO));
    }

    public PersonCompany personCompany(int personId) {
        var r = tenant.dsl()
                .select(HS_TB_01170.FK_EMPR_HS_TB_01170)
                .from(HS_TB_01170)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(personId))
                .fetchOne();
        return r == null ? new PersonCompany(false, null) : new PersonCompany(true, r.value1());
    }

    /** the last 100 messages of the person, active first */
    public List<MessageRow> ofPerson(int personId) {
        var m = MSG_PESSOAS_API;
        return tenant.dsl()
                .selectFrom(m)
                .where(m.FK_PESSOA.eq(personId))
                .orderBy(m.CK_ATIVO.desc(), m.DT_CRIADO.desc())
                .limit(100)
                .fetch(MessagesDAO::row);
    }

    public MessageRow insert(
            int personId,
            String text,
            String mode,
            LocalDate start,
            LocalDate end,
            String createdBy,
            int durationSeconds) {
        var m = MSG_PESSOAS_API;
        return tenant.dsl()
                .insertInto(m)
                .set(m.FK_PESSOA, personId)
                .set(m.DS_TEXTO, text)
                .set(m.DS_MODO, mode)
                .set(m.DT_INICIO, start)
                .set(m.DT_FIM, end)
                .set(m.DS_CRIADO_POR, createdBy)
                .set(m.NM_DURACAO, durationSeconds)
                .returning()
                .fetchOne(MessagesDAO::row);
    }

    /** the person of a message; null when the message does not exist */
    public Integer personOf(int id) {
        return tenant.dsl()
                .select(MSG_PESSOAS_API.FK_PESSOA)
                .from(MSG_PESSOAS_API)
                .where(MSG_PESSOAS_API.PK_ID.eq(id))
                .fetchOne(MSG_PESSOAS_API.FK_PESSOA);
    }

    public void deactivate(int id) {
        tenant.dsl()
                .update(MSG_PESSOAS_API)
                .set(MSG_PESSOAS_API.CK_ATIVO, false)
                .where(MSG_PESSOAS_API.PK_ID.eq(id))
                .execute();
    }

    /** the messages active today for the person and, in a double link, for the other records of the same CPF */
    public List<MessageRow> activeForApp(int personId, String cpfKey) {
        var m = MSG_PESSOAS_API;
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        Condition sameCpf = cpfKey == null || cpfKey.length() != 11
                ? falseCondition()
                : coalesce(p.CK_DPLV_HS_TB_01170, inline(false))
                        .isTrue()
                        .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpfKey));
        var links = select(p.PK_ID_HS_TB_01170)
                .from(p)
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.eq(personId).or(sameCpf));
        return tenant.dsl()
                .selectFrom(m)
                .where(m.FK_PESSOA.in(links))
                .and(m.CK_ATIVO.isTrue())
                .and(m.DT_INICIO.isNull().or(m.DT_INICIO.le(currentLocalDate())))
                .and(m.DT_FIM.isNull().or(m.DT_FIM.ge(currentLocalDate())))
                .and(m.DS_MODO.eq(ONCE).and(m.DT_LIDA.isNotNull()).not())
                .orderBy(m.DT_CRIADO)
                .fetch(MessagesDAO::row);
    }

    /** the CPF key (last 11 digits) of the person's document; null when there is none */
    public String cpfKey(int personId) {
        return tenant.dsl()
                .select(PersonConditions.cpfKey(HS_TB_01175.DS_CPF_NUMERO))
                .from(HS_TB_01175)
                .where(HS_TB_01175.FK_ID_TB_01170.eq(personId))
                .limit(1)
                .fetchOne(0, String.class);
    }

    /** one more view; a "once" message keeps its first reading date, the others the last one */
    public void markRead(int id) {
        var m = MSG_PESSOAS_API;
        tenant.dsl()
                .update(m)
                .set(m.NM_EXIBICOES, m.NM_EXIBICOES.plus(1))
                .set(
                        m.DT_LIDA,
                        when(m.DS_MODO.eq(ONCE), coalesce(m.DT_LIDA, currentLocalDateTime()))
                                .otherwise(currentLocalDateTime()))
                .where(m.PK_ID.eq(id))
                .execute();
    }
}

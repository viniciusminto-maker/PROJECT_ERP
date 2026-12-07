package com.projecterp.ponto.dao.maintenance;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01700;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01701;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.upper;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.db.TenantDsl;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * Batches of the general maintenance: saved groups of persons (hs_tb_01700 / hs_tb_01701, as the Saturno lots) in the
 * session's tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class BatchesDAO {
    /** hs_tb_01700.id_usuario: Saturno user (no API users there); 1, as before; the login goes to ds_login_api */
    private static final int SATURNO_USER = 1;

    private final TenantDsl tenant;

    /** a batch: id, name, who saved it last and how many persons */
    public record BatchRow(Integer id, String name, String who, int personCount) {}

    public List<BatchRow> list() {
        var l = HS_TB_01700;
        var people = field(selectCount().from(HS_TB_01701).where(HS_TB_01701.FK_ID_TB_01700.eq(l.PK_ID_TB_01700)));
        return tenant.dsl()
                .select(l.PK_ID_TB_01700, l.DS_DESCRICAO, l.DS_LOGIN_API, people)
                .from(l)
                .orderBy(l.DS_DESCRICAO)
                .fetch(r -> new BatchRow(r.value1(), r.value2(), r.value3(), r.value4() == null ? 0 : r.value4()));
    }

    /** the batch with this name (case-insensitive); null when there is none */
    public Integer idByName(String name) {
        var l = HS_TB_01700;
        return tenant.dsl()
                .select(l.PK_ID_TB_01700)
                .from(l)
                .where(upper(l.DS_DESCRICAO).eq(upper(val(name))))
                .limit(1)
                .fetchOne(l.PK_ID_TB_01700);
    }

    public Integer insert(String name, String who) {
        var l = HS_TB_01700;
        return tenant.dsl()
                .insertInto(l)
                .set(l.DS_DESCRICAO, name)
                .set(l.ID_USUARIO, SATURNO_USER)
                .set(l.DS_LOGIN_API, who)
                .set(l.DT_ALTERADO_API, currentLocalDateTime())
                .returningResult(l.PK_ID_TB_01700)
                .fetchOne(l.PK_ID_TB_01700);
    }

    /** who saved the batch last, and when */
    public void touch(int id, String who) {
        var l = HS_TB_01700;
        tenant.dsl()
                .update(l)
                .set(l.DS_LOGIN_API, who)
                .set(l.DT_ALTERADO_API, currentLocalDateTime())
                .where(l.PK_ID_TB_01700.eq(id))
                .execute();
    }

    /** the persons of the batch are replaced by these */
    public void replacePeople(int id, Collection<Integer> people) {
        var x = HS_TB_01701;
        tenant.dsl().deleteFrom(x).where(x.FK_ID_TB_01700.eq(id)).execute();
        var insert = tenant.dsl().insertInto(x, x.FK_ID_TB_01700, x.FK_ID_TB_01170);
        for (Integer p : people) insert = insert.values(id, p);
        if (!people.isEmpty()) insert.execute();
    }

    public void delete(int id) {
        tenant.dsl()
                .deleteFrom(HS_TB_01701)
                .where(HS_TB_01701.FK_ID_TB_01700.eq(id))
                .execute();
        tenant.dsl()
                .deleteFrom(HS_TB_01700)
                .where(HS_TB_01700.PK_ID_TB_01700.eq(id))
                .execute();
    }
}

package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01190;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01191;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.registrations.OvertimeTableSummaryDTO;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.springframework.stereotype.Repository;

/*
 * Overtime tables (hs_tb_01190) and their items (hs_tb_01191: overtime bands 'H', standby 'S', meal 'R', art. 71 'T')
 * of the session's tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class OvertimeTablesDAO {
    /** hs_tb_01190.fk_idu_hs_tb_01300: the Saturno user that owns the row; the API writes 1 (ADR-004) */
    private static final int SATURNO_OWNER = 1;

    private final TenantDsl tenant;

    /** the table header; the four options as stored (null = never set) */
    public record OvertimeTableRow(
            Integer id,
            Integer code,
            String description,
            String type,
            Boolean distinguishesRest,
            Boolean distinguishesCompensated,
            Boolean concatenatesNight,
            Boolean distinguishesMealStandby) {}

    /** an item with its event */
    public record OvertimeItemRow(
            Integer weekday,
            String type,
            Integer sequence,
            Integer total,
            Integer eventId,
            Integer eventCode,
            String eventDescription,
            BigDecimal factor) {}

    private static Condition notDeleted() {
        return coalesce(HS_TB_01190.CK_EXCLUIDO, inline(false)).isFalse();
    }

    public List<OvertimeTableSummaryDTO> list() {
        var t = HS_TB_01190;
        return tenant.dsl()
                .select(t.PK_ID_HS_TB_01190, t.CD_CODIGO, t.DS_DESCRICAO, t.ST_TIPO)
                .from(t)
                .where(notDeleted())
                .orderBy(t.CD_CODIGO)
                .fetch(r -> new OvertimeTableSummaryDTO(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    /** a table (deleted or not); null when there is none */
    public OvertimeTableRow find(int id) {
        var t = HS_TB_01190;
        return tenant.dsl()
                .select(
                        t.PK_ID_HS_TB_01190,
                        t.CD_CODIGO,
                        t.DS_DESCRICAO,
                        t.ST_TIPO,
                        t.CK_DIFERE_DESCANSO,
                        t.CK_DIFERE_COMPENSADO,
                        t.CK_CONCATENA_NOTURNO,
                        t.CK_DIFERE_HEREFEICAO_SOBREAVISO)
                .from(t)
                .where(t.PK_ID_HS_TB_01190.eq(id))
                .fetchOne(r -> new OvertimeTableRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    /** the items of a table with their events, by weekday, type and sequence */
    public List<OvertimeItemRow> items(int tableId) {
        var i = HS_TB_01191;
        var e = HS_TB_01100;
        return tenant.dsl()
                .select(
                        i.CD_SEMANA,
                        i.ST_TIPO,
                        i.CD_SEQUENCIA,
                        i.VL_TOTAL,
                        e.PK_ID_01100,
                        e.CD_COD_01100,
                        e.DS_DESC_01100,
                        e.NR_FTO_01100)
                .from(i)
                .join(e)
                .on(e.PK_ID_01100.eq(i.FK_ID_TB_01100))
                .where(i.FK_ID_TB_01190.eq(tableId))
                .orderBy(i.CD_SEMANA, i.ST_TIPO, i.CD_SEQUENCIA)
                .fetch(r -> new OvertimeItemRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    /** another table not deleted with this code */
    public boolean codeInUse(int code, int exceptId) {
        var t = HS_TB_01190;
        return tenant.dsl()
                .fetchExists(t, t.CD_CODIGO.eq(code).and(notDeleted()).and(t.PK_ID_HS_TB_01190.ne(exceptId)));
    }

    public int nextCode() {
        Integer c = tenant.dsl()
                .select(coalesce(max(HS_TB_01190.CD_CODIGO), inline(0)).plus(1))
                .from(HS_TB_01190)
                .fetchOne(0, Integer.class);
        return c == null ? 1 : c;
    }

    /** a new table (not deleted); its id */
    public int insert(OvertimeTableRow v) {
        var t = HS_TB_01190;
        return tenant.dsl()
                .insertInto(t)
                .set(t.FK_IDU_HS_TB_01300, SATURNO_OWNER)
                .set(t.CD_CODIGO, v.code())
                .set(t.DS_DESCRICAO, v.description())
                .set(t.ST_TIPO, v.type())
                .set(t.CK_DIFERE_DESCANSO, v.distinguishesRest())
                .set(t.CK_DIFERE_COMPENSADO, v.distinguishesCompensated())
                .set(t.CK_CONCATENA_NOTURNO, v.concatenatesNight())
                .set(t.CK_EXCLUIDO, false)
                .set(t.CK_DIFERE_HEREFEICAO_SOBREAVISO, v.distinguishesMealStandby())
                .returningResult(t.PK_ID_HS_TB_01190)
                .fetchOne(t.PK_ID_HS_TB_01190);
    }

    public void update(OvertimeTableRow v) {
        var t = HS_TB_01190;
        tenant.dsl()
                .update(t)
                .set(t.CD_CODIGO, v.code())
                .set(t.DS_DESCRICAO, v.description())
                .set(t.ST_TIPO, v.type())
                .set(t.CK_DIFERE_DESCANSO, v.distinguishesRest())
                .set(t.CK_DIFERE_COMPENSADO, v.distinguishesCompensated())
                .set(t.CK_CONCATENA_NOTURNO, v.concatenatesNight())
                .set(t.CK_DIFERE_HEREFEICAO_SOBREAVISO, v.distinguishesMealStandby())
                .where(t.PK_ID_HS_TB_01190.eq(v.id()))
                .execute();
    }

    public void deleteItems(int tableId) {
        tenant.dsl()
                .deleteFrom(HS_TB_01191)
                .where(HS_TB_01191.FK_ID_TB_01190.eq(tableId))
                .execute();
    }

    /** an item: type H (band, sequence 1..4), S, R or T (sequence 1); total = minutes it goes up to */
    public void insertItem(int tableId, int eventId, int weekday, String type, int sequence, int total) {
        var i = HS_TB_01191;
        tenant.dsl()
                .insertInto(i)
                .set(i.FK_ID_TB_01190, tableId)
                .set(i.FK_ID_TB_01100, eventId)
                .set(i.CD_SEMANA, weekday)
                .set(i.ST_TIPO, type)
                .set(i.CD_SEQUENCIA, sequence)
                .set(i.VL_TOTAL, total)
                .execute();
    }
}

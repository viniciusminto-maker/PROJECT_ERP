package com.projecterp.ponto.dao.personsextra;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01080;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01090;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.enums.ToleranceType;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.TableField;
import org.springframework.stereotype.Repository;

/*
 * Late and overtime tolerances (hs_tb_01090 | hs_tb_01080, the same shape) in the session's tenant. The two tables are
 * described once with their GENERATED columns (no column name built from text); the minutes and the "deduct" flags are
 * in the order entry, break (meal), exit, daily. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class TolerancesDAO {
    /** fk_id_01030: the Saturno user that owns the row; the API writes 1, as before */
    private static final int SATURNO_OWNER = 1;

    /** number of minute fields (entry, break, exit, daily) */
    public static final int FIELDS = 4;

    private final TenantDsl tenant;

    /** a tolerance: id, code, description, minutes (null = not used) and deduct flags, in the field order */
    public record ToleranceRow(
            Integer id, Integer code, String description, List<Integer> minutes, List<Boolean> deducts) {}

    /** the generated columns of one tolerance table */
    private record Columns(
            Table<Record> table,
            TableField<Record, Integer> id,
            TableField<Record, Integer> owner,
            TableField<Record, Integer> code,
            TableField<Record, String> description,
            List<TableField<Record, Integer>> minutes,
            List<TableField<Record, Boolean>> deducts,
            TableField<Record, Boolean> excluded,
            TableField<Record, LocalDateTime> created) {}

    private static final Columns LATE = new Columns(
            HS_TB_01090,
            HS_TB_01090.PK_ID_01090,
            HS_TB_01090.FK_ID_01030,
            HS_TB_01090.CD_COD_01090,
            HS_TB_01090.DS_DESC_01090,
            List.of(
                    HS_TB_01090.NR_MNE_01090,
                    HS_TB_01090.NR_MNI_01090,
                    HS_TB_01090.NR_MNS_01090,
                    HS_TB_01090.NR_MND_01090),
            List.of(
                    HS_TB_01090.CK_MNE_01090,
                    HS_TB_01090.CK_MNI_01090,
                    HS_TB_01090.CK_MNS_01090,
                    HS_TB_01090.CK_MND_01090),
            HS_TB_01090.CK_EXCL_01090,
            HS_TB_01090.DT_CRIC_01090);

    private static final Columns OVERTIME = new Columns(
            HS_TB_01080,
            HS_TB_01080.PK_ID_01080,
            HS_TB_01080.FK_ID_01030,
            HS_TB_01080.CD_COD_01080,
            HS_TB_01080.DS_DESC_01080,
            List.of(
                    HS_TB_01080.NR_MNE_01080,
                    HS_TB_01080.NR_MNI_01080,
                    HS_TB_01080.NR_MNS_01080,
                    HS_TB_01080.NR_MND_01080),
            List.of(
                    HS_TB_01080.CK_MNE_01080,
                    HS_TB_01080.CK_MNI_01080,
                    HS_TB_01080.CK_MNS_01080,
                    HS_TB_01080.CK_MND_01080),
            HS_TB_01080.CK_EXCL_01080,
            HS_TB_01080.DT_CRIC_01080);

    private static Columns of(ToleranceType type) {
        return type == ToleranceType.LATE ? LATE : OVERTIME;
    }

    private static Condition notExcluded(Columns c) {
        return coalesce(c.excluded(), inline(false)).isFalse();
    }

    /** the tolerances not deleted, by code */
    public List<ToleranceRow> list(ToleranceType type) {
        Columns c = of(type);
        List<Field<?>> fields = new ArrayList<>(List.of(c.id(), c.code(), c.description()));
        fields.addAll(c.minutes());
        fields.addAll(c.deducts());
        return tenant.dsl()
                .select(fields)
                .from(c.table())
                .where(notExcluded(c))
                .orderBy(c.code())
                .fetch(r -> {
                    List<Integer> minutes = new ArrayList<>();
                    List<Boolean> deducts = new ArrayList<>();
                    for (var f : c.minutes()) minutes.add(r.get(f));
                    for (var f : c.deducts()) deducts.add(Boolean.TRUE.equals(r.get(f)));
                    return new ToleranceRow(r.get(c.id()), r.get(c.code()), r.get(c.description()), minutes, deducts);
                });
    }

    /** another tolerance (not deleted) already has the code */
    public boolean codeTaken(ToleranceType type, int code, int excludeId) {
        Columns c = of(type);
        return tenant.dsl()
                .fetchExists(c.table(), c.code().eq(code).and(notExcluded(c)).and(c.id().ne(excludeId)));
    }

    /** a new tolerance; returns the id */
    public Integer insert(ToleranceType type, ToleranceRow values) {
        Columns c = of(type);
        var insert = tenant.dsl()
                .insertInto(c.table())
                .set(c.owner(), SATURNO_OWNER)
                .set(c.code(), values.code())
                .set(c.description(), values.description())
                .set(c.excluded(), false)
                .set(c.created(), currentLocalDateTime());
        for (int i = 0; i < FIELDS; i++)
            insert = insert.set(c.minutes().get(i), values.minutes().get(i))
                    .set(c.deducts().get(i), values.deducts().get(i));
        return insert.returningResult(c.id()).fetchOne(c.id());
    }

    public void update(ToleranceType type, int id, ToleranceRow values) {
        Columns c = of(type);
        var update =
                tenant.dsl().update(c.table()).set(c.code(), values.code()).set(c.description(), values.description());
        for (int i = 0; i < FIELDS; i++)
            update = update.set(c.minutes().get(i), values.minutes().get(i))
                    .set(c.deducts().get(i), values.deducts().get(i));
        update.where(c.id().eq(id)).execute();
    }
}

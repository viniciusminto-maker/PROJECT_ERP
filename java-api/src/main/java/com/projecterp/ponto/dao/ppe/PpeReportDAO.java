package com.projecterp.ponto.dao.ppe;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ALMOX_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_ESTOQUE_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MATERIAL_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.EPI_MOV_ITEM_API;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/* The reads only the PPE reports need (Excel/PDF): materials of each movement, stock with values and material photos. */
@Repository
@RequiredArgsConstructor
public class PpeReportDAO {
    private final TenantDsl tenant;

    /** a stock line with the value (quantity x unit price of the material) */
    public record StockValueRow(
            String warehouse,
            String warehouseName,
            int materialId,
            String code,
            String description,
            String caNumber,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal total) {}

    /** the material ids of each movement, in id order */
    public Map<Integer, List<Integer>> movementMaterials(Collection<Integer> movementIds) {
        Map<Integer, List<Integer>> out = new LinkedHashMap<>();
        if (movementIds.isEmpty()) return out;
        var i = EPI_MOV_ITEM_API;
        tenant.dsl()
                .select(i.MOV_ID, i.MATERIAL_ID)
                .from(i)
                .where(i.MOV_ID.in(movementIds))
                .orderBy(i.MOV_ID, i.MATERIAL_ID)
                .fetch()
                .forEach(r -> out.computeIfAbsent(r.value1(), k -> new java.util.ArrayList<>())
                        .add(r.value2()));
        return out;
    }

    /** stock other than zero of the active materials that control stock (warehouses null = all), by warehouse */
    public List<StockValueRow> stockByWarehouse(Collection<String> warehouses) {
        var e = EPI_ESTOQUE_API.as("e");
        var m = EPI_MATERIAL_API.as("m");
        var a = EPI_ALMOX_API.as("a");
        return tenant.dsl()
                .select(
                        a.CODIGO,
                        a.DESCRICAO,
                        m.ID,
                        m.CODIGO,
                        m.DESCRICAO,
                        m.CA,
                        e.QUANTIDADE,
                        m.VALOR_UNIT,
                        e.QUANTIDADE
                                .mul(coalesce(m.VALOR_UNIT, inline(BigDecimal.ZERO)))
                                .cast(SQLDataType.NUMERIC(14, 2)))
                .from(e)
                .join(m)
                .on(m.ID.eq(e.MATERIAL_ID))
                .join(a)
                .on(a.CODIGO.eq(e.ALMOX))
                .where(m.ATIVO.isTrue())
                .and(m.CONTROLA_ESTOQUE.isTrue())
                .and(e.QUANTIDADE.ne(0))
                .and(warehouses == null ? DSL.noCondition() : e.ALMOX.in(warehouses))
                .orderBy(a.CODIGO, m.DESCRICAO)
                .fetch(r -> new StockValueRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9()));
    }

    /** the photos of the materials that have one */
    public Map<Integer, byte[]> materialPhotos(Collection<Integer> ids) {
        Map<Integer, byte[]> out = new LinkedHashMap<>();
        if (ids.isEmpty()) return out;
        var m = EPI_MATERIAL_API;
        tenant.dsl()
                .select(m.ID, m.FOTO)
                .from(m)
                .where(m.ID.in(ids))
                .and(m.FOTO.isNotNull())
                .fetch()
                .forEach(r -> out.put(r.value1(), r.value2()));
        return out;
    }
}

package com.projecterp.ponto.dao.ppe;

import static com.projecterp.ponto.jooq.entities.master.Tables.EPI_CAEPI_API;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.max;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jooq.InsertValuesStep13;
import org.jooq.Record;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/*
 * The official CA registry (CAEPI / MTE) in the master database (epi_caepi_api): lookups and the full replacement after
 * a download, in one master transaction. jOOQ only (MasterDsl).
 */
@Repository
@RequiredArgsConstructor
public class CaepiDAO {
    /** rows per INSERT when the registry is replaced */
    static final int BATCH = 3000;

    private final MasterDsl master;

    /** a CA of the registry */
    public record CaRow(
            String ca,
            LocalDate validUntil,
            String status,
            String cnpj,
            String manufacturer,
            String nature,
            String equipment,
            String description,
            String brand,
            String reference,
            String color,
            String approvedFor,
            String standard) {}

    /** validity and status of a CA */
    public record Validity(LocalDate validUntil, String status) {}

    /** how many CAs and the last download */
    public record Status(int count, OffsetDateTime updatedAt) {}

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public Status status() {
        var c = EPI_CAEPI_API;
        return master.dsl()
                .select(count(), max(c.ATUALIZADO_EM))
                .from(c)
                .fetchOne(r -> new Status(r.value1(), r.value2()));
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public CaRow find(String ca) {
        var c = EPI_CAEPI_API;
        return master.dsl().selectFrom(c).where(c.CA.eq(ca)).fetchOne(CaepiDAO::row);
    }

    /** validity and status of each CA found (the others are missing from the map) */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public Map<String, Validity> validity(Collection<String> cas) {
        if (cas.isEmpty()) return Map.of();
        var c = EPI_CAEPI_API;
        return master.dsl().select(c.CA, c.VALIDADE, c.SITUACAO).from(c).where(c.CA.in(cas)).fetch().stream()
                .collect(Collectors.toMap(r -> r.value1(), r -> new Validity(r.value2(), r.value3()), (a, b) -> a));
    }

    /** the whole registry replaced by the rows downloaded (all or nothing) */
    @Transactional(transactionManager = "masterTransactionManager")
    public void replaceAll(List<CaRow> rows) {
        var c = EPI_CAEPI_API;
        master.dsl().deleteFrom(c).execute();
        for (int i = 0; i < rows.size(); i += BATCH) {
            InsertValuesStep13<
                            Record,
                            String,
                            LocalDate,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String,
                            String>
                    insert = master.dsl()
                            .insertInto(
                                    c,
                                    c.CA,
                                    c.VALIDADE,
                                    c.SITUACAO,
                                    c.CNPJ,
                                    c.FABRICANTE,
                                    c.NATUREZA,
                                    c.EQUIPAMENTO,
                                    c.DESCRICAO,
                                    c.MARCA,
                                    c.REFERENCIA,
                                    c.COR,
                                    c.APROVADO_PARA,
                                    c.NORMA);
            for (CaRow r : rows.subList(i, Math.min(rows.size(), i + BATCH)))
                insert = insert.values(
                        r.ca(),
                        r.validUntil(),
                        r.status(),
                        r.cnpj(),
                        r.manufacturer(),
                        r.nature(),
                        r.equipment(),
                        r.description(),
                        r.brand(),
                        r.reference(),
                        r.color(),
                        r.approvedFor(),
                        r.standard());
            insert.execute();
        }
    }

    private static CaRow row(Record r) {
        var c = EPI_CAEPI_API;
        return new CaRow(
                r.get(c.CA),
                r.get(c.VALIDADE),
                r.get(c.SITUACAO),
                r.get(c.CNPJ),
                r.get(c.FABRICANTE),
                r.get(c.NATUREZA),
                r.get(c.EQUIPAMENTO),
                r.get(c.DESCRICAO),
                r.get(c.MARCA),
                r.get(c.REFERENCIA),
                r.get(c.COR),
                r.get(c.APROVADO_PARA),
                r.get(c.NORMA));
    }
}

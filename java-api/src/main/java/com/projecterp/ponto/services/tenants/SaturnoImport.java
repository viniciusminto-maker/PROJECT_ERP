package com.projecterp.ponto.services.tenants;

import com.projecterp.ponto.dao.imports.SaturnoDAO;
import com.projecterp.ponto.dao.tenants.TenantProvisioningDAO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Full import of a Saturno database into a new tenant: the Saturno is read in Java (SaturnoDAO, mssql-jdbc, read-only
 * login, the same reader of Settings -> Import) and each table goes straight to the new schema in batches
 * (TenantProvisioningDAO.loadRows, jOOQ). No Python process, no CSV files, no psql.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SaturnoImport {
    /** API tables are never copied from a Saturno database */
    static final List<String> API_TABLES =
            List.of("usuarios_api", "sessoes_api", "dispositivos_api", "tenants_api", "usuarios_empresas_api");

    private final SaturnoDAO saturno;

    void load(TenantJob job, TenantProvisioningDAO.Session s, String schema, String origin, String server) {
        job.step("Lendo o banco " + origin + " do Saturno…");
        List<SaturnoDAO.ExportedTable> tables = saturno.exportTables(
                server,
                origin,
                s.columns(schema, API_TABLES),
                progress -> job.stage("Lendo do Saturno — " + progress),
                (table, columns, rows) -> {
                    job.stage("Gravando " + table + " — " + rows.size() + " linha(s)…");
                    s.loadRows(schema, table, columns, rows);
                });
        long total = tables.stream().mapToLong(SaturnoDAO.ExportedTable::rows).sum();
        long withRows = tables.stream().filter(t -> t.rows() > 0).count();
        job.step(withRows + " tabela(s) e " + total + " linha(s) importadas de " + origin + ".");
        log.info("Saturno {} imported into {}: {} table(s), {} row(s)", origin, schema, withRows, total);
    }
}

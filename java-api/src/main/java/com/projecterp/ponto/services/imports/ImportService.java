package com.projecterp.ponto.services.imports;

import com.projecterp.ponto.dao.imports.ImportDAO;
import com.projecterp.ponto.dao.imports.SaturnoDAO;
import com.projecterp.ponto.dtos.imports.ImportDefaultsDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO;
import com.projecterp.ponto.dtos.imports.SaturnoDatabaseDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Saturno import (master only, admin port): the Saturno databases of a SQL Server, the defaults of a target tenant and
 * the registration import (companies, departments, cost centers, jobs, schedules and employees). The Saturno is read
 * in Java (SaturnoDAO, mssql-jdbc; the old importacao/saturno.py process is no longer called) and the target is written
 * in one transaction of the chosen tenant (ImportDAO.inTransaction): a simulation does everything and rolls it back;
 * an error leaves nothing written. One import at a time per instance (as before).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ImportService {
    private final SaturnoDAO saturno;
    private final ImportDAO imports;
    private final AtomicBoolean running = new AtomicBoolean(false);

    /** databases of the server (empty = SATURNO_SERVER) that have the Saturno tables */
    public List<SaturnoDatabaseDTO> sources(String server) {
        return saturno.databases(server).stream()
                .map(d -> new SaturnoDatabaseDTO(d.name(), d.tables(), d.employees()))
                .toList();
    }

    /** parameters and schedules of the target tenant; 404 when the tenant does not exist */
    public ImportDefaultsDTO defaults(String tenant) {
        if (!imports.exists(tenant)) throw new NotFoundException("Base não encontrada.");
        return imports.defaults(tenant);
    }

    /** reads the registration of the Saturno and writes it in the tenant (simulate = rolls back at the end) */
    public RegistrationImportResultDTO importRegistration(RegistrationImportDTO body, CredentialsDTO who) {
        if (!imports.exists(body.tenant())) throw new BusinessException("Escolha a base de destino.");
        if (!running.compareAndSet(false, true))
            throw new ConflictException("Já existe uma importação rodando. Aguarde terminar.", "IMPORT_RUNNING");
        try {
            boolean simulate = body.simulateOrDefault();
            SaturnoDAO.Registration data = saturno.registration(body.serverOrEmpty(), body.origin());
            RegistrationImportResultDTO result =
                    imports.inTransaction(body.tenant(), simulate, target -> new RegistrationImporter(target, data)
                            .run(body.parameterCode(), body.scheduleCode(), simulate));
            log.info(
                    "[import] {} imported the Saturno {} into {} (simulated={}): {} employee(s), {} skipped",
                    who.login(),
                    body.origin(),
                    body.tenant(),
                    simulate,
                    result.employees().imported(),
                    result.employees().skipped());
            return result;
        } finally {
            running.set(false);
        }
    }
}

package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dao.routines.CleanupDAO;
import com.projecterp.ponto.dao.routines.RoutinesDAO;
import com.projecterp.ponto.model.PeriodRules.Period;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.fiscal.ArpRecordService;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/*
 * The units of work of the routines, each in a transaction of its own (REQUIRES_NEW, as each one opened its own
 * BEGIN/COMMIT before): one employee recalculated or imported, the AFD punches stored, the cleanup (all or nothing) and
 * the day of one employee opened for the daily point. A failure rolls back only that unit; the caller decides what to
 * do with it (count as an error of the job, or go on).
 * The periods go to the engine as the old text dates did: start and end at 00:00.
 */
@Service
@RequiredArgsConstructor
public class RoutineStepsService {
    private final CalculationRoutinesDAO engine;
    private final RoutinesDAO routines;
    private final CleanupDAO cleanup;
    private final AuditDAO audit;
    private final ArpRecordService arp;

    /** imports the raw punches and recalculates the employee in each band */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recalculateEmployee(int employeeId, List<Period> bands) {
        for (Period b : bands) {
            engine.importRaw(employeeId, b.start().atStartOfDay(), b.end().atStartOfDay());
            engine.recalculate(employeeId, b.start().atStartOfDay(), b.end().atStartOfDay());
        }
    }

    /** only imports the raw punches of the employee in each band (AFD without recalculation) */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void importEmployee(int employeeId, List<Period> bands) {
        for (Period b : bands)
            engine.importRaw(employeeId, b.start().atStartOfDay(), b.end().atStartOfDay());
    }

    /** stores the new punches of the AFD (series locked), registers the clock and writes the operations log */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void storeAfd(AfdBatch batch, CredentialsDTO who) {
        routines.lockSerial(batch.serial());
        routines.insertRawPunches(batch.serial(), batch.model(), batch.punches());
        arp.registerClock(batch.serial(), batch.clockType(), batch.cnpj(), batch.companyName());
        audit.log(who, "I", "HS_TB_01311", batch.auditText());
    }

    /** what storeAfd writes */
    public record AfdBatch(
            String serial,
            String model,
            List<RoutinesDAO.RawPunch> punches,
            String clockType,
            String cnpj,
            String companyName,
            String auditText) {}

    /** deletes every item (all or nothing) and writes the operations log; returns the rows deleted per item key */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Map<String, Integer> cleanup(
            List<CleanupDAO.Item> items, CleanupDAO.Filter filter, String auditPrefix, CredentialsDTO who) {
        Map<String, Integer> deleted = new LinkedHashMap<>();
        for (CleanupDAO.Item it : items) {
            if (it.key().equals("marcacoes")) cleanup.deletePunchLinks(it, filter);
            deleted.put(it.key(), cleanup.delete(it, filter));
        }
        StringBuilder s = new StringBuilder();
        for (CleanupDAO.Item it : items) {
            if (!s.isEmpty()) s.append(' ');
            s.append(it.table().getName()).append('=').append(deleted.get(it.key()));
        }
        audit.log(who, "D", "LIMPEZA", RoutinesTexts.cut(auditPrefix + s));
        return deleted;
    }

    /** daily point: imports the day of the employee and, when new punches came, opens (aligns) the day again */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void openDay(int employeeId, LocalDate day) {
        int before = routines.punchCountAround(employeeId, day);
        engine.importRaw(employeeId, day.atStartOfDay(), day.atStartOfDay());
        if (routines.punchCountAround(employeeId, day) > before)
            engine.align(employeeId, day.atStartOfDay(), day.atStartOfDay());
    }
}

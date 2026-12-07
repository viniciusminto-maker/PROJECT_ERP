package com.projecterp.ponto.services.dayopening;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.dayopening.DayOpeningDAO;
import com.projecterp.ponto.exceptions.ClientErrors;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/*
 * Day opening (03/11/2026): right after midnight, TODAY of every active employee is opened and calculated by the same
 * calculation engine as the timesheet (CalculationRoutinesDAO), so the day exists with the planned schedule and the
 * hours/events before anyone punches. One transaction per employee: one person with an error does not stop the others.
 * Runs in the tenant of the current credentials (DayOpeningJob sets the system credentials of each tenant).
 */
@Service
public class DayOpeningService {

    public record Result(int opened, List<String> failures) {}

    private final CalculationRoutinesDAO routines;
    private final DayOpeningDAO dao;
    private final TransactionTemplate transaction;

    public DayOpeningService(
            CalculationRoutinesDAO routines,
            DayOpeningDAO dao,
            @Qualifier("transactionManager") PlatformTransactionManager transactionManager) {
        this.routines = routines;
        this.dao = dao;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public Result execute(LocalDate day) {
        if (!routines.engineAvailable()) return new Result(0, List.of());
        int ok = 0;
        List<String> failures = new ArrayList<>();
        for (int employee : dao.activeEmployees()) {
            try {
                transaction.executeWithoutResult(
                        s -> routines.recalculate(employee, day.atStartOfDay(), day.atTime(23, 59, 59)));
                ok++;
            } catch (RuntimeException e) {
                failures.add(employee + ": " + ClientErrors.message("day opening " + employee, e));
            }
        }
        return new Result(ok, failures);
    }
}

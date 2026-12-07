package com.projecterp.ponto.services.closure;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.closure.ClosureDAO;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/*
 * Processes ONE employee of a closure job in a transaction of his own (an error rolls back only his work and the job
 * goes on with the others): recalculates up to today when the engine exists, closes the hour bank and saves the
 * summary of the period.
 */
@Service
@RequiredArgsConstructor
public class ClosureEmployeeProcessor {
    private final CalculationRoutinesDAO engine;
    private final ClosureDAO closure;

    /** what to do with the employee: recalculate?, close the hour bank (settle P/N/A or null)?, summary end */
    public record Step(boolean recalculate, boolean closeBank, String settle, LocalDate summaryEnd) {}

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(int employeeId, LocalDate start, LocalDate end, Step step) {
        if (step.recalculate()) recalculateUntilToday(employeeId, start, end);
        if (step.closeBank()) closure.closeHourBank(employeeId, start, end, step.settle());
        closure.saveSummary(employeeId, start, step.summaryEnd() != null ? step.summaryEnd() : end);
    }

    /** a day that has not come yet is not calculated: calculates up to today */
    private void recalculateUntilToday(int employeeId, LocalDate start, LocalDate end) {
        LocalDate today = DateUtils.todayDate();
        LocalDate calcEnd = end.isAfter(today) ? today : end;
        if (calcEnd.isBefore(start)) return;
        engine.importRaw(employeeId, start.atStartOfDay(), calcEnd.atStartOfDay());
        engine.recalculate(employeeId, start.atStartOfDay(), calcEnd.atStartOfDay());
    }
}
